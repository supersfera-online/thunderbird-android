package net.thunderbird.feature.mcp.network

import java.net.Inet4Address
import java.net.NetworkInterface

internal object LanAddressProvider {
    fun ipv4Address(): String? {
        val interfaces = NetworkInterface.getNetworkInterfaces() ?: return null
        val candidates = mutableListOf<String>()
        var siteLocal: String? = null
        for (networkInterface in interfaces) {
            if (!networkInterface.isUp || networkInterface.isLoopback) continue
            for (address in networkInterface.inetAddresses) {
                val host = hostIfUsable(address) ?: continue
                if (address.isSiteLocalAddress && siteLocal == null) {
                    siteLocal = host
                } else {
                    candidates += host
                }
            }
        }
        return siteLocal ?: candidates.firstOrNull()
    }

    private fun hostIfUsable(address: java.net.InetAddress): String? {
        if (address !is Inet4Address || address.isLoopbackAddress) return null
        return address.hostAddress
    }
}
