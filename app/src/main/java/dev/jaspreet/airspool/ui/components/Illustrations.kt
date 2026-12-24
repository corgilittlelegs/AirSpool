package dev.jaspreet.airspool.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.dp
import dev.jaspreet.airspool.scan.ScanProgressPhase
import dev.jaspreet.airspool.ui.theme.AirSpoolThemeTokens

private val SmoothEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/** Sleek monoline phone → curved USB-C cable with flowing data beads → printer silhouette. */
@Composable
fun UsbConnectionIllustration(
    modifier: Modifier = Modifier,
) {
    val surface = MaterialTheme.colorScheme.surface
    val surfaceHigh = MaterialTheme.colorScheme.surfaceContainerHigh
    val outline = MaterialTheme.colorScheme.outlineVariant
    val primary = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val ok = AirSpoolThemeTokens.semantic.ok

    val transition = rememberInfiniteTransition(label = "usb_flow")
    // Normalized 0..1 fraction so dash movement loops seamlessly at every density & scale.
    val dashFraction by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "usb_dash_fraction",
    )
    val ledAlpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = SmoothEase),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "usb_led_alpha",
    )

    Canvas(modifier = modifier.fillMaxWidth().height(116.dp)) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val scale = (w / 280.dp.toPx()).coerceIn(0.75f, 1.2f)
        fun s(dpVal: Float) = dpVal.dp.toPx() * scale

        val strokeW = 1.75.dp.toPx()

        // Left: Phone
        val phoneW = s(40f)
        val phoneH = s(70f)
        val phoneLeft = cx - s(104f)
        val phoneTop = (h - phoneH) / 2f
        drawRoundRect(
            color = surfaceHigh,
            topLeft = Offset(phoneLeft, phoneTop),
            size = Size(phoneW, phoneH),
            cornerRadius = CornerRadius(s(10f), s(10f)),
        )
        drawRoundRect(
            color = outline,
            topLeft = Offset(phoneLeft, phoneTop),
            size = Size(phoneW, phoneH),
            cornerRadius = CornerRadius(s(10f), s(10f)),
            style = Stroke(width = strokeW),
        )
        // Phone speaker pill
        drawRoundRect(
            color = outline,
            topLeft = Offset(phoneLeft + (phoneW - s(12f)) / 2f, phoneTop + s(6f)),
            size = Size(s(12f), s(2.5f)),
            cornerRadius = CornerRadius(s(2f), s(2f)),
        )
        // Phone screen accent dot
        drawCircle(
            color = primaryContainer,
            radius = s(8f),
            center = Offset(phoneLeft + phoneW / 2f, phoneTop + phoneH / 2f),
        )
        drawCircle(
            color = primary,
            radius = s(3.2f),
            center = Offset(phoneLeft + phoneW / 2f, phoneTop + phoneH / 2f),
        )

        // Right: Printer
        val printerW = s(58f)
        val printerH = s(48f)
        val printerLeft = cx + s(46f)
        val printerTop = (h - printerH) / 2f + s(4f)

        // Input paper sticking up
        drawRoundRect(
            color = surface,
            topLeft = Offset(printerLeft + s(11f), printerTop - s(14f)),
            size = Size(s(36f), s(20f)),
            cornerRadius = CornerRadius(s(3f), s(3f)),
        )
        drawRoundRect(
            color = outline,
            topLeft = Offset(printerLeft + s(11f), printerTop - s(14f)),
            size = Size(s(36f), s(20f)),
            cornerRadius = CornerRadius(s(3f), s(3f)),
            style = Stroke(width = strokeW * 0.85f),
        )
        // Printer body
        drawRoundRect(
            color = surfaceHigh,
            topLeft = Offset(printerLeft, printerTop),
            size = Size(printerW, printerH),
            cornerRadius = CornerRadius(s(10f), s(10f)),
        )
        drawRoundRect(
            color = outline,
            topLeft = Offset(printerLeft, printerTop),
            size = Size(printerW, printerH),
            cornerRadius = CornerRadius(s(10f), s(10f)),
            style = Stroke(width = strokeW),
        )
        // Output slot
        drawRoundRect(
            color = surface,
            topLeft = Offset(printerLeft + s(12f), printerTop + printerH - s(14f)),
            size = Size(s(34f), s(7f)),
            cornerRadius = CornerRadius(s(2.5f), s(2.5f)),
        )
        // LED
        drawCircle(
            color = ok.copy(alpha = ledAlpha),
            radius = s(2.6f),
            center = Offset(printerLeft + s(11f), printerTop + s(11f)),
        )

        // Curved USB cable path (seats snugly at phone & printer edges)
        val startX = phoneLeft + phoneW
        val startY = phoneTop + phoneH - s(14f)
        val endX = printerLeft - s(2f)
        val endY = printerTop + printerH / 2f + s(2f)

        val cablePath = Path().apply {
            moveTo(startX, startY)
            cubicTo(
                startX + s(34f), startY + s(24f),
                endX - s(36f), endY - s(24f),
                endX, endY,
            )
        }
        drawPath(
            path = cablePath,
            color = outline,
            style = Stroke(width = s(2.6f), cap = StrokeCap.Round),
        )
        val dashOn = s(6f)
        val dashOff = s(14f)
        val dashPeriod = dashOn + dashOff
        drawPath(
            path = cablePath,
            color = primary,
            style = Stroke(
                width = s(2.2f),
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(dashOn, dashOff), dashPeriod * dashFraction),
            ),
        )
        // USB-C plug cap
        drawRoundRect(
            color = primary,
            topLeft = Offset(endX - s(3f), endY - s(4.5f)),
            size = Size(s(9f), s(9f)),
            cornerRadius = CornerRadius(s(2.5f), s(2.5f)),
        )
    }
}

/** Calm concentric mDNS broadcast radar rings pulsing around a minimal printer glyph. */
@Composable
fun WirelessSharingIllustration(
    modifier: Modifier = Modifier,
) {
    val ok = AirSpoolThemeTokens.semantic.ok
    val okSoft = AirSpoolThemeTokens.semantic.okContainer
    val surface = MaterialTheme.colorScheme.surface

    val transition = rememberInfiniteTransition(label = "mdns_beacon")
    val p1 by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = SmoothEase),
            repeatMode = RepeatMode.Restart,
        ),
        label = "ring1",
    )
    val p2 = (p1 + 0.5f) % 1f

    Canvas(modifier = modifier.fillMaxWidth().height(112.dp)) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val baseRadius = 22.dp.toPx()
        val maxRadius = 50.dp.toPx()

        listOf(p1, p2).forEach { progress ->
            val r = baseRadius + (maxRadius - baseRadius) * progress
            val alpha = (1f - progress) * 0.55f
            drawCircle(
                color = ok.copy(alpha = alpha),
                radius = r,
                center = center,
                style = Stroke(width = 1.6.dp.toPx()),
            )
        }

        // Center badge
        drawCircle(color = okSoft, radius = baseRadius, center = center)
        drawCircle(color = ok.copy(alpha = 0.7f), radius = baseRadius, center = center, style = Stroke(1.5.dp.toPx()))

        // Minimal printer icon inside circle
        val bodyW = 22.dp.toPx()
        val bodyH = 13.dp.toPx()
        drawRoundRect(
            color = ok,
            topLeft = Offset(center.x - bodyW / 2f, center.y - bodyH / 2f + 1.dp.toPx()),
            size = Size(bodyW, bodyH),
            cornerRadius = CornerRadius(3.5.dp.toPx(), 3.5.dp.toPx()),
        )
        // Top paper
        drawRoundRect(
            color = surface,
            topLeft = Offset(center.x - 6.5.dp.toPx(), center.y - bodyH / 2f - 5.dp.toPx()),
            size = Size(13.dp.toPx(), 7.dp.toPx()),
            cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx()),
        )
        drawRoundRect(
            color = ok,
            topLeft = Offset(center.x - 6.5.dp.toPx(), center.y - bodyH / 2f - 5.dp.toPx()),
            size = Size(13.dp.toPx(), 7.dp.toPx()),
            cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx()),
            style = Stroke(width = 1.3.dp.toPx()),
        )
        // Bottom output slot
        drawRoundRect(
            color = surface,
            topLeft = Offset(center.x - 6.5.dp.toPx(), center.y + 3.dp.toPx()),
            size = Size(13.dp.toPx(), 3.dp.toPx()),
            cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx()),
        )
    }
}

/** Expressive printing animation: paper gliding out of the slot + sweeping CMYK printhead beam. */
@Composable
fun PrintingIllustration(
    modifier: Modifier = Modifier,
) {
    val surface = MaterialTheme.colorScheme.surface
    val surfaceHigh = MaterialTheme.colorScheme.surfaceContainerHigh
    val outline = MaterialTheme.colorScheme.outlineVariant
    val primary = MaterialTheme.colorScheme.primary
    val sem = AirSpoolThemeTokens.semantic

    val transition = rememberInfiniteTransition(label = "printing_anim")
    val paperProgress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = SmoothEase),
            repeatMode = RepeatMode.Restart,
        ),
        label = "paper_feed",
    )
    val headShift by transition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 950, easing = SmoothEase),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "head_sweep",
    )

    Canvas(modifier = modifier.fillMaxWidth().height(118.dp)) {
        val cx = size.width / 2f
        val bodyW = 136.dp.toPx()
        val bodyH = 34.dp.toPx()
        val bodyLeft = cx - bodyW / 2f
        val bodyTop = 28.dp.toPx()
        val strokeW = 1.6.dp.toPx()

        // Input paper peeking from top
        drawRoundRect(
            color = surfaceHigh,
            topLeft = Offset(cx - 28.dp.toPx(), 8.dp.toPx()),
            size = Size(56.dp.toPx(), 24.dp.toPx()),
            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
        )
        drawRoundRect(
            color = outline,
            topLeft = Offset(cx - 28.dp.toPx(), 8.dp.toPx()),
            size = Size(56.dp.toPx(), 24.dp.toPx()),
            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
            style = Stroke(strokeW * 0.85f),
        )

        // Emerging printed page (clipped below output slot)
        val slotY = bodyTop + bodyH - 8.dp.toPx()
        clipRect(
            left = cx - 44.dp.toPx(),
            top = slotY + 2.dp.toPx(),
            right = cx + 44.dp.toPx(),
            bottom = size.height,
        ) {
            val offsetY = (-46.dp.toPx()) + (54.dp.toPx() * paperProgress)
            val pageAlpha = when {
                paperProgress < 0.08f -> paperProgress / 0.08f
                paperProgress > 0.84f -> (1f - paperProgress) / 0.16f
                else -> 1f
            }.coerceIn(0f, 1f)
            val pageW = 60.dp.toPx()
            val pageH = 48.dp.toPx()
            val pLeft = cx - pageW / 2f
            val pTop = slotY + offsetY

            drawRoundRect(
                color = Color.White.copy(alpha = pageAlpha),
                topLeft = Offset(pLeft, pTop),
                size = Size(pageW, pageH),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
            )
            drawRoundRect(
                color = outline.copy(alpha = pageAlpha),
                topLeft = Offset(pLeft, pTop),
                size = Size(pageW, pageH),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                style = Stroke(1.2.dp.toPx()),
            )
            // Printed lines & micro graphics
            drawRoundRect(
                color = primary.copy(alpha = 0.85f * pageAlpha),
                topLeft = Offset(pLeft + 8.dp.toPx(), pTop + 10.dp.toPx()),
                size = Size(28.dp.toPx(), 4.dp.toPx()),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
            )
            drawRoundRect(
                color = Color(0xFF94A3B8).copy(alpha = 0.65f * pageAlpha),
                topLeft = Offset(pLeft + 8.dp.toPx(), pTop + 18.dp.toPx()),
                size = Size(42.dp.toPx(), 2.5.dp.toPx()),
                cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx()),
            )
            drawRoundRect(
                color = Color(0xFF94A3B8).copy(alpha = 0.45f * pageAlpha),
                topLeft = Offset(pLeft + 8.dp.toPx(), pTop + 24.dp.toPx()),
                size = Size(34.dp.toPx(), 2.5.dp.toPx()),
                cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx()),
            )
            drawRoundRect(
                color = sem.inkCyan.copy(alpha = 0.28f * pageAlpha),
                topLeft = Offset(pLeft + 8.dp.toPx(), pTop + 31.dp.toPx()),
                size = Size(20.dp.toPx(), 9.dp.toPx()),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
            )
            drawRoundRect(
                color = sem.inkMagenta.copy(alpha = 0.24f * pageAlpha),
                topLeft = Offset(pLeft + 31.dp.toPx(), pTop + 31.dp.toPx()),
                size = Size(20.dp.toPx(), 9.dp.toPx()),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
            )
        }

        // Main Printer Chassis
        drawRoundRect(
            color = surfaceHigh,
            topLeft = Offset(bodyLeft, bodyTop),
            size = Size(bodyW, bodyH),
            cornerRadius = CornerRadius(11.dp.toPx(), 11.dp.toPx()),
        )
        drawRoundRect(
            color = outline,
            topLeft = Offset(bodyLeft, bodyTop),
            size = Size(bodyW, bodyH),
            cornerRadius = CornerRadius(11.dp.toPx(), 11.dp.toPx()),
            style = Stroke(strokeW),
        )
        // Slot recess
        val slotW = 80.dp.toPx()
        val slotLeft = cx - slotW / 2f
        drawRoundRect(
            color = surface,
            topLeft = Offset(slotLeft, slotY),
            size = Size(slotW, 6.dp.toPx()),
            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
        )

        // Pulsing status LED
        drawCircle(
            color = primary.copy(alpha = 0.45f + 0.55f * ((headShift + 1f) / 2f)),
            radius = 3.2.dp.toPx(),
            center = Offset(bodyLeft + 16.dp.toPx(), bodyTop + 12.dp.toPx()),
        )

        // Sweeping CMYK Printhead Light Bar inside slot
        val beamW = 30.dp.toPx()
        val beamCenter = cx + headShift * (slotW / 2f - beamW / 2f - 4.dp.toPx())
        drawRoundRect(
            brush = Brush.horizontalGradient(
                colors = listOf(Color.Transparent, sem.inkCyan, sem.inkMagenta, sem.inkYellow, Color.Transparent),
                startX = beamCenter - beamW / 2f,
                endX = beamCenter + beamW / 2f,
            ),
            topLeft = Offset(beamCenter - beamW / 2f, slotY + 1.dp.toPx()),
            size = Size(beamW, 4.dp.toPx()),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
        )
    }
}

/**
 * Flatbed glass scanning animation driven strictly by real [ScanProgressPhase].
 * Zero fake percentage — visual motion matches hardware phase:
 * - STARTING: soft warm-up glow at top edge
 * - SCANNER_WORKING: optical cyan beam sweeping continuously
 * - RECEIVING_IMAGE: sweeping beam + progressive color document reveal wipe
 * - READY: revealed document + crisp checkmark badge
 * - FAILED: muted document + error indicator
 */
@Composable
fun ScanningIllustration(
    phase: ScanProgressPhase?,
    modifier: Modifier = Modifier,
) {
    val sem = AirSpoolThemeTokens.semantic
    val surface = MaterialTheme.colorScheme.surface
    val surfaceHigh = MaterialTheme.colorScheme.surfaceContainerHigh
    val outline = MaterialTheme.colorScheme.outlineVariant
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    val transition = rememberInfiniteTransition(label = "scan_anim")
    val sweep by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = SmoothEase),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "scan_beam_sweep",
    )
    val reveal by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = SmoothEase),
            repeatMode = RepeatMode.Restart,
        ),
        label = "scan_reveal",
    )
    val pulse by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = SmoothEase),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "scan_pulse",
    )

    val activePhase = phase ?: ScanProgressPhase.SCANNER_WORKING

    Box(
        modifier = modifier.fillMaxWidth().height(112.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .width(142.dp)
                .height(94.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(surfaceHigh)
                .border(1.5.dp, outline, RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center,
        ) {
            // Base ghost document under glass
            Column(
                modifier = Modifier
                    .width(92.dp)
                    .height(66.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(surface)
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(Modifier.width(42.dp).height(6.dp).clip(RoundedCornerShape(3.dp)).background(muted.copy(alpha = 0.25f)))
                Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(muted.copy(alpha = 0.16f)))
                Box(Modifier.fillMaxWidth(0.75f).height(4.dp).clip(RoundedCornerShape(2.dp)).background(muted.copy(alpha = 0.16f)))
                Spacer(Modifier.weight(1f))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(Modifier.weight(1f).height(16.dp).clip(RoundedCornerShape(3.dp)).background(sem.scan.copy(alpha = 0.18f)))
                    Box(Modifier.weight(1f).height(16.dp).clip(RoundedCornerShape(3.dp)).background(muted.copy(alpha = 0.12f)))
                }
            }

            // Crisp revealed scanned image layer (RECEIVING_IMAGE wipe or full on READY)
            val revealFraction = when (activePhase) {
                ScanProgressPhase.RECEIVING_IMAGE -> reveal
                ScanProgressPhase.READY -> 1f
                else -> 0f
            }
            if (revealFraction > 0f) {
                Column(
                    modifier = Modifier
                        .width(92.dp)
                        .height(66.dp)
                        .drawWithContent {
                            clipRect(bottom = size.height * revealFraction) {
                                this@drawWithContent.drawContent()
                            }
                        }
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White)
                        .border(1.dp, sem.scan.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Box(Modifier.width(42.dp).height(6.dp).clip(RoundedCornerShape(3.dp)).background(Color(0xFF0F172A)))
                    Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFF94A3B8)))
                    Box(Modifier.fillMaxWidth(0.75f).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFF94A3B8)))
                    Spacer(Modifier.weight(1f))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(
                            Modifier.weight(1f).height(16.dp).clip(RoundedCornerShape(3.dp))
                                .background(Brush.linearGradient(listOf(sem.inkCyan, Color(0xFF2563EB)))),
                        )
                        Box(
                            Modifier.weight(1f).height(16.dp).clip(RoundedCornerShape(3.dp))
                                .background(Brush.linearGradient(listOf(sem.inkYellow, sem.inkMagenta))),
                        )
                    }
                }
            }

            // Optical beam overlay
            if (activePhase != ScanProgressPhase.READY && activePhase != ScanProgressPhase.FAILED) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Align beam directly with the 66dp document centered inside the 94dp glass bed.
                    val docTop = 14.dp.toPx()
                    val docHeight = 66.dp.toPx()
                    val beamY = when (activePhase) {
                        ScanProgressPhase.STARTING -> docTop
                        ScanProgressPhase.RECEIVING_IMAGE -> docTop + docHeight * reveal
                        else -> docTop + docHeight * sweep
                    }
                    val beamAlpha = if (activePhase == ScanProgressPhase.STARTING) pulse else 1f
                    // Glow trail
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.Transparent, sem.scan.copy(alpha = 0.35f * beamAlpha), Color.Transparent),
                            startY = beamY - 14.dp.toPx(),
                            endY = beamY + 14.dp.toPx(),
                        ),
                        topLeft = Offset(0f, beamY - 14.dp.toPx()),
                        size = Size(size.width, 28.dp.toPx()),
                    )
                    // Sharp laser bar
                    drawLine(
                        color = sem.scan.copy(alpha = beamAlpha),
                        start = Offset(0f, beamY),
                        end = Offset(size.width, beamY),
                        strokeWidth = 3.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
            }

            // Completion or error badge
            if (activePhase == ScanProgressPhase.READY || activePhase == ScanProgressPhase.FAILED) {
                val badgeBg = if (activePhase == ScanProgressPhase.READY) sem.ok else sem.err
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(badgeBg),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (activePhase == ScanProgressPhase.READY) Icons.Rounded.Check else Icons.Rounded.PriorityHigh,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
    }
}

/** Calm breathing amber halo used when low ink or warning state needs attention. */
@Composable
fun WarningIllustration(
    modifier: Modifier = Modifier,
) {
    val warn = AirSpoolThemeTokens.semantic.warn
    val warnSoft = AirSpoolThemeTokens.semantic.warnContainer

    val transition = rememberInfiniteTransition(label = "warn_breathe")
    val scale by transition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = SmoothEase),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "warn_scale",
    )

    Canvas(modifier = modifier.fillMaxWidth().height(96.dp)) {
        val center = Offset(size.width / 2f, size.height / 2f)
        drawCircle(
            color = warn.copy(alpha = 0.22f),
            radius = 34.dp.toPx() * scale,
            center = center,
            style = Stroke(width = 1.8.dp.toPx()),
        )
        drawCircle(
            color = warnSoft,
            radius = 24.dp.toPx(),
            center = center,
        )
        drawCircle(
            color = warn.copy(alpha = 0.7f),
            radius = 24.dp.toPx(),
            center = center,
            style = Stroke(width = 1.5.dp.toPx()),
        )
        // Crisp exclamation mark
        drawLine(
            color = warn,
            start = Offset(center.x, center.y - 9.dp.toPx()),
            end = Offset(center.x, center.y + 3.dp.toPx()),
            strokeWidth = 3.dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawCircle(
            color = warn,
            radius = 2.dp.toPx(),
            center = Offset(center.x, center.y + 9.dp.toPx()),
        )
    }
}

/** Indeterminate multi-color shimmer strip representing active printing/encoding. */
@Composable
fun CmykShimmerBar(
    modifier: Modifier = Modifier,
) {
    val sem = AirSpoolThemeTokens.semantic
    val track = MaterialTheme.colorScheme.surfaceContainerHigh
    val transition = rememberInfiniteTransition(label = "cmyk_shimmer")
    val phase by transition.animateFloat(
        initialValue = -0.6f,
        targetValue = 1.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmer_phase",
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(5.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(track),
    ) {
        val bandW = size.width * 0.65f
        val startX = size.width * phase
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(Color.Transparent, sem.inkCyan, sem.inkMagenta, sem.inkYellow, sem.ok, Color.Transparent),
                startX = startX,
                endX = startX + bandW,
            ),
            topLeft = Offset.Zero,
            size = size,
        )
    }
}
