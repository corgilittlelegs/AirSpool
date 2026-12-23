package dev.jaspreet.printserver.service

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import java.net.Inet4Address

object WifiAddress {
    /** IPv4 address of the active/validated Wi-Fi interface, or null when Wi-Fi is down.
     *  Servers bind here — never 0.0.0.0. */
    fun get(context: Context): Inet4Address? {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val active = cm.activeNetwork
        val activeCaps = active?.let(cm::getNetworkCapabilities)
        val wifi = if (activeCaps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true) {
            active
        } else {
            @Suppress("DEPRECATION")
            val candidates = cm.allNetworks.filter {
                cm.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
            }
            candidates.firstOrNull {
                cm.getNetworkCapabilities(it)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
            } ?: candidates.firstOrNull()
        } ?: return null
        val ipv4s = cm.getLinkProperties(wifi)?.linkAddresses
            ?.map { it.address }
            ?.filterIsInstance<Inet4Address>()
            ?.filterNot { it.isLoopbackAddress }
            ?: return null
        return ipv4s.firstOrNull { !it.isLinkLocalAddress } ?: ipv4s.firstOrNull()
    }
}
