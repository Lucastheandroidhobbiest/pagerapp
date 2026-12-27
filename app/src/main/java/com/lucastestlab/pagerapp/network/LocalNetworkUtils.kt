package com.lucastestlab.pagerapp.network

import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface

object LocalNetworkUtils {

    fun getLocalIpv4Address(): String {
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()?.toList() ?: return ""
            val active = interfaces.filter { it.isUp && !it.isLoopback }
            val prioritized = active.sortedByDescending { iface ->
                val name = iface.name.lowercase()
                when {
                    name.startsWith("wlan") || name.startsWith("wifi") -> 3
                    name.startsWith("ap") || name.startsWith("swlan") -> 2
                    name.startsWith("eth") -> 1
                    else -> 0
                }
            }
            for (iface in prioritized) {
                for (addr in iface.inetAddresses.toList()) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                        return addr.hostAddress ?: ""
                    }
                }
            }
            ""
        }.getOrDefault("")
    }

    fun getBroadcastAddresses(): List<InetAddress> {
        val result = linkedSetOf<InetAddress>()
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()?.toList() ?: emptyList()
            for (iface in interfaces) {
                if (!iface.isUp || iface.isLoopback) continue
                for (interfaceAddr in iface.interfaceAddresses) {
                    val broadcast = interfaceAddr.broadcast
                    if (broadcast is Inet4Address) {
                        result.add(broadcast)
                    }
                }
            }
        }
        runCatching {
            result.add(InetAddress.getByName("255.255.255.255"))
        }
        return result.toList()
    }
}
