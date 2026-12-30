package com.alaka_ala.flora.data.profile.network.lan

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import java.net.Inet4Address

/**
 * Адреса именно Wi-Fi/Ethernet-сетей. Мобильный интернет и loopback не годятся
 * для обмена между устройствами, поэтому их не показываем и не используем.
 */
internal class LanBackupNetwork(private val context: Context) {

    fun hasLanTransport(): Boolean {
        val connectivity = context.getSystemService(ConnectivityManager::class.java)
            ?: return false
        return lanNetworks(connectivity).isNotEmpty()
    }

    fun localIpv4Hosts(): List<String> {
        val connectivity = context.getSystemService(ConnectivityManager::class.java)
            ?: return emptyList()
        return lanNetworks(connectivity)
            .flatMap { network ->
                runCatching {
                    connectivity.getLinkProperties(network)?.linkAddresses.orEmpty()
                }.getOrDefault(emptyList())
            }
            .mapNotNull { link ->
                val address = link.address as? Inet4Address ?: return@mapNotNull null
                if (address.isLoopbackAddress || address.isLinkLocalAddress) return@mapNotNull null
                address.hostAddress
            }
            .filter { it.isNotBlank() }
            .distinct()
            .take(4)
    }

    // allNetworks нужен, чтобы найти Wi-Fi/Ethernet и под активным VPN; на
    // поддерживаемых API другого способа перечислить такие сети нет.
    @Suppress("DEPRECATION")
    private fun lanNetworks(connectivity: ConnectivityManager): List<android.net.Network> {
        val networks = runCatching { connectivity.allNetworks.toList() }.getOrDefault(emptyList())
        return networks.filter { network ->
            val capabilities = runCatching {
                connectivity.getNetworkCapabilities(network)
            }.getOrNull() ?: return@filter false
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        }
    }
}
