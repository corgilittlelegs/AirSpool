package dev.jaspreet.printserver.discovery

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.util.Log

class NsdAdvertiser(context: Context) : DiscoveryAdvertiser {
    private val nsd = context.getSystemService(Context.NSD_SERVICE) as NsdManager
    private val registrationsLock = Any()
    private val registrations = mutableListOf<TrackedRegistration>()
    private var stopped = false

    private enum class RegState { PENDING, REGISTERED, DONE }

    private class TrackedRegistration {
        var state: RegState = RegState.PENDING
        lateinit var listener: NsdManager.RegistrationListener
    }

    override fun advertiseIpp(name: String, port: Int, txt: Map<String, String>) {
        val info = NsdServiceInfo().apply {
            serviceName = name
            // The ",_universal" subtype is how macOS's Add Printer picker positively
            // flags a Bonjour service as AirPrint-capable during discovery, before it
            // ever reads TXT records or does an IPP round trip. Without it, Auto
            // Select falls through to a generic (and here, doomed) driver-database
            // lookup instead of trusting the IPP-Everywhere self-declaration.
            serviceType = "_ipp._tcp,_universal"
            setPort(port)
            txt.forEach { (k, v) -> setAttribute(k, v) }
        }
        register(info)
    }

    override fun advertiseRaw(name: String, port: Int) {
        val info = NsdServiceInfo().apply {
            serviceName = name
            serviceType = "_pdl-datastream._tcp"
            setPort(port)
        }
        register(info)
    }

    override fun advertiseEscl(name: String, port: Int, txt: Map<String, String>) {
        val info = NsdServiceInfo().apply {
            serviceName = name
            serviceType = "_uscan._tcp"
            setPort(port)
            txt.forEach { (k, v) -> setAttribute(k, v) }
        }
        register(info)
    }

    private fun register(info: NsdServiceInfo) {
        val tracked = TrackedRegistration()
        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(i: NsdServiceInfo) {
                Log.i(TAG, "Registered ${i.serviceName} ${i.serviceType}")
                val unregisterNow = synchronized(registrationsLock) {
                    if (stopped || tracked.state == RegState.DONE) {
                        tracked.state = RegState.DONE
                        registrations.remove(tracked)
                        true
                    } else {
                        tracked.state = RegState.REGISTERED
                        false
                    }
                }
                if (unregisterNow) {
                    runCatching { nsd.unregisterService(this) }
                }
            }
            override fun onRegistrationFailed(i: NsdServiceInfo, error: Int) {
                Log.e(TAG, "Registration failed: $error")
                synchronized(registrationsLock) {
                    tracked.state = RegState.DONE
                    registrations.remove(tracked)
                }
            }
            override fun onServiceUnregistered(i: NsdServiceInfo) {
                Log.i(TAG, "Unregistered ${i.serviceName}")
                synchronized(registrationsLock) {
                    tracked.state = RegState.DONE
                    registrations.remove(tracked)
                }
            }
            override fun onUnregistrationFailed(i: NsdServiceInfo, error: Int) {
                Log.e(TAG, "Unregistration failed: $error")
                synchronized(registrationsLock) {
                    tracked.state = RegState.DONE
                    registrations.remove(tracked)
                }
            }
        }
        tracked.listener = listener
        synchronized(registrationsLock) {
            if (stopped) return
            registrations += tracked
        }
        try {
            nsd.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener)
        } catch (e: Exception) {
            Log.e(TAG, "registerService threw synchronously for ${info.serviceType}", e)
            synchronized(registrationsLock) {
                tracked.state = RegState.DONE
                registrations.remove(tracked)
            }
        }
    }

    override fun stopAll() {
        val toUnregister = synchronized(registrationsLock) {
            stopped = true
            registrations.filter { it.state == RegState.REGISTERED }.map { reg ->
                reg.state = RegState.DONE
                reg.listener
            }.also { registrations.clear() }
        }
        toUnregister.forEach { runCatching { nsd.unregisterService(it) } }
    }

    private companion object { const val TAG = "NsdAdvertiser" }
}
