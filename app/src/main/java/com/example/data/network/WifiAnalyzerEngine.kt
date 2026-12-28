package com.example.data.network

import android.Manifest
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.ScanResult
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.data.model.ChannelRecommendation
import com.example.data.model.Formatters
import com.example.data.model.NearbyWifiNetwork
import com.example.data.model.SignalQuality
import com.example.data.model.WifiBandFilter
import com.example.data.model.WifiLinkSnapshot
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.net.Inet4Address
import kotlin.math.abs
import kotlin.math.pow

class WifiAnalyzerEngine(private val context: Context) {

    private val wifiManager =
        context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val locationManager =
        context.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    fun hasLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun isLocationEnabled(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching { locationManager.isLocationEnabled }.getOrDefault(false)
        } else {
            runCatching {
                locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                    locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
            }.getOrDefault(false)
        }
    }

    @Suppress("DEPRECATION")
    @SuppressLint("MissingPermission")
    fun readWifiLinkSnapshot(previousHistory: List<Int>): WifiLinkSnapshot {
        val hasPerm = hasLocationPermission()
        val locEnabled = isLocationEnabled()
        val wifiEnabled = runCatching { wifiManager.isWifiEnabled }.getOrDefault(false)

        val activeNetwork = connectivityManager.activeNetwork
        val caps = activeNetwork?.let { connectivityManager.getNetworkCapabilities(it) }
        val isWifiActive = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val linkProps = activeNetwork?.let { connectivityManager.getLinkProperties(it) }

        val wifiInfo: WifiInfo? = when {
            isWifiActive && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> {
                (caps.transportInfo as? WifiInfo) ?: runCatching { wifiManager.connectionInfo }.getOrNull()
            }
            wifiEnabled -> runCatching { wifiManager.connectionInfo }.getOrNull()
            else -> null
        }

        val isConnected = isWifiActive && wifiInfo != null && wifiInfo.networkId != -1 ||
            (isWifiActive && wifiInfo != null && wifiInfo.rssi in -119..-1)

        val rawRssi = wifiInfo?.rssi?.takeIf { it in -119..-1 }
        val newHistory = if (rawRssi != null && isConnected) {
            (previousHistory + rawRssi).takeLast(60)
        } else {
            previousHistory
        }

        val rawSsid = wifiInfo?.ssid?.trim('"')
        val ssid = when {
            !isConnected -> "Not connected"
            !rawSsid.isNullOrBlank() && rawSsid != "<unknown ssid>" -> rawSsid
            !hasPerm -> "Hidden (location needed)"
            else -> "Connected Wi-Fi"
        }

        val rawBssid = wifiInfo?.bssid
        val bssid = if (!rawBssid.isNullOrBlank() && rawBssid != "02:00:00:00:00:00") {
            rawBssid.uppercase()
        } else {
            "—"
        }

        val freqMhz = wifiInfo?.frequency?.takeIf { it > 0 } ?: 0
        val channel = if (freqMhz > 0) Formatters.frequencyToChannel(freqMhz) else 0
        val txSpeed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            wifiInfo?.txLinkSpeedMbps?.coerceAtLeast(0) ?: 0
        } else {
            wifiInfo?.linkSpeed?.coerceAtLeast(0) ?: 0
        }
        val rxSpeed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            wifiInfo?.rxLinkSpeedMbps?.coerceAtLeast(0) ?: 0
        } else {
            wifiInfo?.linkSpeed?.coerceAtLeast(0) ?: 0
        }
        val maxSpeed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            wifiInfo?.maxSupportedTxLinkSpeedMbps?.coerceAtLeast(0) ?: 0
        } else {
            0
        }

        val standard = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && wifiInfo != null) {
            when (wifiInfo.wifiStandard) {
                ScanResult.WIFI_STANDARD_11BE -> "Wi-Fi 7 (802.11be)"
                ScanResult.WIFI_STANDARD_11AX -> "Wi-Fi 6 (802.11ax)"
                ScanResult.WIFI_STANDARD_11AC -> "Wi-Fi 5 (802.11ac)"
                ScanResult.WIFI_STANDARD_11N -> "Wi-Fi 4 (802.11n)"
                ScanResult.WIFI_STANDARD_LEGACY -> "Legacy (802.11a/b/g)"
                else -> "—"
            }
        } else {
            when {
                freqMhz >= 5925 -> "Wi-Fi 6E"
                freqMhz >= 5000 -> "5 GHz"
                freqMhz >= 2400 -> "2.4 GHz"
                else -> "—"
            }
        }

        val connectedScanMatch = if (hasPerm && rawBssid != null) {
            runCatching {
                wifiManager.scanResults.firstOrNull { it.BSSID.equals(rawBssid, ignoreCase = true) }
            }.getOrNull()
        } else null

        val ipv4 = linkProps?.linkAddresses
            ?.firstOrNull { it.address is Inet4Address }
            ?.let { it.address.hostAddress to it.prefixLength }

        val gateway = linkProps?.routes
            ?.firstOrNull { it.isDefaultRoute && it.gateway is Inet4Address }
            ?.gateway?.hostAddress ?: "—"

        val dns = linkProps?.dnsServers?.mapNotNull { it.hostAddress } ?: emptyList()

        return WifiLinkSnapshot(
            isWifiEnabled = wifiEnabled,
            isConnected = isConnected,
            hasLocationPermission = hasPerm,
            isLocationEnabled = locEnabled,
            ssid = ssid,
            bssid = bssid,
            rssiDbm = rawRssi,
            signalPercent = SignalQuality.percentFromDbm(rawRssi),
            quality = SignalQuality.fromDbm(rawRssi),
            frequencyMhz = freqMhz,
            channel = channel,
            bandLabel = Formatters.bandLabel(freqMhz),
            channelWidthMhz = connectedScanMatch?.let { channelWidthMhz(it.channelWidth) },
            txLinkSpeedMbps = txSpeed,
            rxLinkSpeedMbps = rxSpeed,
            maxSupportedLinkSpeedMbps = maxSpeed,
            wifiStandard = standard,
            ipAddress = ipv4?.first ?: "—",
            gateway = gateway,
            subnetMask = ipv4?.second?.let { prefixToSubnetMask(it) } ?: "—",
            dnsServers = dns,
            rssiHistory = newHistory,
        )
    }

    @Suppress("DEPRECATION")
    fun triggerScan(): Boolean {
        if (!hasLocationPermission()) return false
        return runCatching { wifiManager.startScan() }.getOrDefault(false)
    }

    @SuppressLint("MissingPermission")
    fun readNearbyNetworks(connectedBssid: String): List<NearbyWifiNetwork> {
        if (!hasLocationPermission()) return emptyList()
        val results = runCatching { wifiManager.scanResults }.getOrDefault(emptyList())
        return results.mapNotNull { result ->
            val band = Formatters.frequencyToBand(result.frequency) ?: return@mapNotNull null
            val ssid = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                result.wifiSsid?.toString()?.trim('"').orEmpty()
            } else {
                @Suppress("DEPRECATION")
                result.SSID.orEmpty()
            }.ifBlank { "<Hidden Network>" }

            val bssid = result.BSSID?.uppercase().orEmpty()
            NearbyWifiNetwork(
                ssid = ssid,
                bssid = bssid,
                rssiDbm = result.level,
                frequencyMhz = result.frequency,
                channel = Formatters.frequencyToChannel(result.frequency),
                channelWidthMhz = channelWidthMhz(result.channelWidth),
                band = band,
                security = parseSecurity(result.capabilities),
                isConnectedAp = connectedBssid != "—" && bssid == connectedBssid.uppercase(),
            )
        }.sortedByDescending { it.rssiDbm }
    }

    fun observeScanUpdates(connectedBssidProvider: () -> String): Flow<List<NearbyWifiNetwork>> = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                trySend(readNearbyNetworks(connectedBssidProvider()))
            }
        }
        val filter = IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION)
        ContextCompat.registerReceiver(
            context,
            receiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        trySend(readNearbyNetworks(connectedBssidProvider()))
        awaitClose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    fun recommendBestChannel(
        networks: List<NearbyWifiNetwork>,
        band: WifiBandFilter,
    ): ChannelRecommendation? {
        val bandNetworks = networks.filter { it.band == band && !it.isConnectedAp }
        val candidates = when (band) {
            WifiBandFilter.BAND_2_4 -> listOf(1, 6, 11)
            WifiBandFilter.BAND_5 -> listOf(36, 40, 44, 48, 149, 153, 157, 161)
            WifiBandFilter.BAND_6 -> listOf(1, 5, 21, 37, 53, 69, 85)
        }
        if (bandNetworks.isEmpty() && networks.none { it.band == band }) return null

        return candidates.map { ch ->
            var interference = 0.0
            var overlaps = 0
            for (ap in bandNetworks) {
                val dist = abs(ap.channel - ch)
                val overlapRadius = if (band == WifiBandFilter.BAND_2_4) 4 else 2
                if (dist <= overlapRadius) {
                    overlaps++
                    // Convert dBm to relative linear power weighting
                    val linear = 10.0.pow((ap.rssiDbm + 100) / 10.0)
                    val falloff = 1.0 - (dist.toDouble() / (overlapRadius + 1))
                    interference += linear * falloff
                }
            }
            ChannelRecommendation(ch, interference, overlaps)
        }.minByOrNull { it.interferenceScore }
    }

    private fun channelWidthMhz(width: Int): Int = when (width) {
        ScanResult.CHANNEL_WIDTH_40MHZ -> 40
        ScanResult.CHANNEL_WIDTH_80MHZ -> 80
        ScanResult.CHANNEL_WIDTH_160MHZ -> 160
        ScanResult.CHANNEL_WIDTH_80MHZ_PLUS_MHZ -> 160
        ScanResult.CHANNEL_WIDTH_320MHZ -> 320
        else -> 20
    }

    private fun parseSecurity(capabilities: String?): String {
        val caps = capabilities.orEmpty().uppercase()
        return when {
            caps.contains("SAE") || caps.contains("WPA3") -> "WPA3"
            caps.contains("WPA2") -> "WPA2"
            caps.contains("WPA") -> "WPA"
            caps.contains("WEP") -> "WEP"
            else -> "Open"
        }
    }

    private fun prefixToSubnetMask(prefix: Int): String {
        val p = prefix.coerceIn(0, 32)
        val mask = if (p == 0) 0 else (-1 shl (32 - p))
        return "${(mask ushr 24) and 0xFF}.${(mask ushr 16) and 0xFF}.${(mask ushr 8) and 0xFF}.${mask and 0xFF}"
    }
}
