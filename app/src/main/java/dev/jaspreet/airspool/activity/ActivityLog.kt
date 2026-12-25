package dev.jaspreet.airspool.activity

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicInteger

enum class ActivityKind { PRINT, SCAN }

enum class ActivityStatus { PRINTING, PRINTED, FAILED, SCANNING, SCANNED }

data class ActivityEntry(
    val id: Int,
    val tier: Int,                     // 1 or 2
    val name: String,                  // Tier 2: client-sent job name; Tier 1: "Print request"; eSCL: scan summary
    val status: ActivityStatus,
    val startedAt: Long,
    val completedAt: Long? = null,
    val clientAddress: String? = null,
    val sizeBytes: Long? = null,
    val format: String? = null,        // Tier 2 print & eSCL scan
    val failureReason: String? = null,
    val jobId: Int? = null,            // Tier 2 print only — the underlying JobQueue job id, for retry/cancel
    val kind: ActivityKind = ActivityKind.PRINT,
)

/**
 * Session-only, in-memory activity feed (print jobs, eSCL scans, and access events).
 * Mirrors the ServerState singleton pattern (service/ServerState.kt) — a plain object
 * with a MutableStateFlow, no DI.
 */
object ActivityLog {
    private const val MAX_ENTRIES = 200

    private val nextId = AtomicInteger(1)
    private val _entries = MutableStateFlow<List<ActivityEntry>>(emptyList())
    val entries: StateFlow<List<ActivityEntry>> = _entries.asStateFlow()

    /** Creates a new entry (newest-first) and returns its id for later [update] calls. */
    fun record(
        tier: Int,
        name: String,
        status: ActivityStatus,
        startedAt: Long = System.currentTimeMillis(),
        clientAddress: String? = null,
        sizeBytes: Long? = null,
        format: String? = null,
        jobId: Int? = null,
        kind: ActivityKind = ActivityKind.PRINT,
    ): Int {
        val id = nextId.getAndIncrement()
        val entry = ActivityEntry(
            id = id, tier = tier, name = name, status = status, startedAt = startedAt,
            clientAddress = clientAddress, sizeBytes = sizeBytes, format = format, jobId = jobId,
            kind = kind,
        )
        _entries.update { (listOf(entry) + it).take(MAX_ENTRIES) }
        return id
    }

    /** No-op if [id] isn't present (e.g. it already scrolled off the cap). */
    fun update(id: Int, transform: (ActivityEntry) -> ActivityEntry) {
        _entries.update { list -> list.map { if (it.id == id) transform(it) else it } }
    }

    fun clear() { _entries.value = emptyList() }
}
