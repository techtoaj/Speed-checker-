package com.example.data.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.TrafficStats
import android.net.wifi.WifiInfo
import android.os.Build
import com.example.data.model.ActiveConnectionInfo
import com.example.data.model.DataUsageSnapshot
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.isActive
import java.net.Inet4Address
import kotlin.coroutines.coroutineContext

class NetworkMonitor(private val context: Context) {

    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    fun observeConnectionInfo(): Flow<ActiveConnectionInfo> = callbackFlow {
        val emitCurrent = {
            trySend(readCurrentConnectionInfo())
        }

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { emitCurrent() }
            override fun onLost(network: Network) { emitCurrent() }
            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                emitCurrent()
            }
            override fun onLinkPropertiesChanged(network: Network, linkProperties: android.net.LinkProperties) {
                emitCurrent()
            }
        }

        emitCurrent()
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        runCatching {
            connectivityManager.registerNetworkCallback(request, callback)
        }

        awaitClose {
            runCatching { connectivityManager.unregisterNetworkCallback(callback) }
        }
    }

    fun readCurrentConnectionInfo(): ActiveConnectionInfo {
        val activeNetwork = connectivityManager.activeNetwork
            ?: return ActiveConnectionInfo()
        val caps = connectivityManager.getNetworkCapabilities(activeNetwork)
            ?: return ActiveConnectionInfo()
        val linkProps = connectivityManager.getLinkProperties(activeNetwork)

        val isWifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
        val isCellular = caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
        val isEthernet = caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        val isVpn = caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
        val validated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        val metered = !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)

        val transportLabel = when {
            isWifi -> "Wi-Fi"
            isCellular -> "Cellular"
            isEthernet -> "Ethernet"
            isVpn -> "VPN"
            else -> "Connected"
        }

        var signalDbm: Int? = null
        var frequencyMhz: Int? = null
        var linkSpeedMbps: Int? = null
        var wifiName: String? = null

        if (isWifi && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val info = caps.transportInfo as? WifiInfo
            if (info != null) {
                if (info.rssi in -119..-1) signalDbm = info.rssi
                if (info.frequency > 0) frequencyMhz = info.frequency
                if (info.linkSpeed > 0) linkSpeedMbps = info.linkSpeed
                val rawSsid = info.ssid?.trim('"')
                if (!rawSsid.isNullOrBlank() && rawSsid != "<unknown ssid>") {
                    wifiName = rawSsid
                }
            }
        }

        val networkName = when {
            isWifi -> wifiName ?: "Wi-Fi Network"
            isCellular -> "Mobile Data"
            isEthernet -> "Ethernet LAN"
            else -> transportLabel
        }

        val ipv4 = linkProps?.linkAddresses
            ?.firstOrNull { it.address is Inet4Address }
            ?.address?.hostAddress
            ?: linkProps?.linkAddresses?.firstOrNull()?.address?.hostAddress
            ?: "—"

        val gateway = linkProps?.routes
            ?.firstOrNull { it.isDefaultRoute && it.gateway is Inet4Address }
            ?.gateway?.hostAddress
            ?: linkProps?.routes?.firstOrNull { it.isDefaultRoute }?.gateway?.hostAddress
            ?: "—"

        val dnsServers = linkProps?.dnsServers
            ?.mapNotNull { it.hostAddress }
            ?: emptyList()

        return ActiveConnectionInfo(
            isConnected = true,
            hasValidatedInternet = validated,
            transportType = transportLabel,
            networkName = networkName,
            isMetered = metered,
            isVpn = isVpn,
            linkDownstreamKbps = caps.linkDownstreamBandwidthKbps.coerceAtLeast(0),
            linkUpstreamKbps = caps.linkUpstreamBandwidthKbps.coerceAtLeast(0),
            ipAddress = ipv4,
            gateway = gateway,
            dnsServers = dnsServers,
            interfaceName = linkProps?.interfaceName ?: "—",
            signalDbm = signalDbm,
            frequencyMhz = frequencyMhz,
            linkSpeedMbps = linkSpeedMbps,
        )
    }

    fun observeDataUsage(sessionBaseRx: () -> Long, sessionBaseTx: () -> Long): Flow<DataUsageSnapshot> = flow {
        var prevTotalRx = safeTraffic(TrafficStats.getTotalRxBytes())
        var prevTotalTx = safeTraffic(TrafficStats.getTotalTxBytes())
        var prevTimeMs = System.currentTimeMillis()
        val rxHistory = ArrayDeque<Float>(40)
        val txHistory = ArrayDeque<Float>(40)

        while (coroutineContext.isActive) {
            delay(1_000L)
            val nowMs = System.currentTimeMillis()
            val dtSec = ((nowMs - prevTimeMs) / 1000.0).coerceAtLeast(0.5)

            val totalRx = safeTraffic(TrafficStats.getTotalRxBytes())
            val totalTx = safeTraffic(TrafficStats.getTotalTxBytes())
            val mobileRx = safeTraffic(TrafficStats.getMobileRxBytes())
            val mobileTx = safeTraffic(TrafficStats.getMobileTxBytes())

            val rateRx = ((totalRx - prevTotalRx).coerceAtLeast(0L) / dtSec).toLong()
            val rateTx = ((totalTx - prevTotalTx).coerceAtLeast(0L) / dtSec).toLong()

            prevTotalRx = totalRx
            prevTotalTx = totalTx
            prevTimeMs = nowMs

            rxHistory.addLast(rateRx / 1024f)
            txHistory.addLast(rateTx / 1024f)
            if (rxHistory.size > 40) rxHistory.removeFirst()
            if (txHistory.size > 40) txHistory.removeFirst()

            emit(
                DataUsageSnapshot(
                    liveRxBytesPerSec = rateRx,
                    liveTxBytesPerSec = rateTx,
                    sessionRxBytes = (totalRx - sessionBaseRx()).coerceAtLeast(0L),
                    sessionTxBytes = (totalTx - sessionBaseTx()).coerceAtLeast(0L),
                    totalWifiRxBytes = (totalRx - mobileRx).coerceAtLeast(0L),
                    totalWifiTxBytes = (totalTx - mobileTx).coerceAtLeast(0L),
                    totalMobileRxBytes = mobileRx,
                    totalMobileTxBytes = mobileTx,
                    rateHistoryRxKbps = rxHistory.toList(),
                    rateHistoryTxKbps = txHistory.toList(),
                )
            )
        }
    }

    fun currentTotalRx(): Long = safeTraffic(TrafficStats.getTotalRxBytes())
    fun currentTotalTx(): Long = safeTraffic(TrafficStats.getTotalTxBytes())

    private fun safeTraffic(value: Long): Long =
        if (value == TrafficStats.UNSUPPORTED.toLong() || value < 0L) 0L else value
}
