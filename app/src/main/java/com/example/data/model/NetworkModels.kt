package com.example.data.model

enum class SpeedUnit(val label: String, val shortLabel: String) {
    MBPS("Mbps", "Mbps"),
    MB_S("MB/s", "MB/s"),
    KBPS("Kbps", "Kbps");

    fun format(mbps: Double): Pair<String, String> {
        return when (this) {
            MBPS -> {
                val value = if (mbps >= 100.0) String.format("%.1f", mbps)
                else if (mbps >= 10.0) String.format("%.1f", mbps)
                else String.format("%.2f", mbps)
                value to shortLabel
            }
            MB_S -> {
                val mbs = mbps / 8.0
                val value = if (mbs >= 100.0) String.format("%.1f", mbs)
                else String.format("%.2f", mbs)
                value to shortLabel
            }
            KBPS -> {
                val kbps = mbps * 1000.0
                val value = if (kbps >= 1000.0) String.format("%.0f", kbps)
                else String.format("%.0f", kbps)
                value to shortLabel
            }
        }
    }
}

enum class TestPhase {
    IDLE,
    PING,
    DOWNLOAD,
    UPLOAD,
    COMPLETE,
    CANCELLED,
    ERROR,
}

enum class SignalQuality(val label: String) {
    EXCELLENT("Excellent"),
    GOOD("Good"),
    FAIR("Fair"),
    WEAK("Weak"),
    NONE("No Signal");

    companion object {
        fun fromDbm(dbm: Int?): SignalQuality = when {
            dbm == null || dbm <= -120 -> NONE
            dbm >= -50 -> EXCELLENT
            dbm >= -60 -> GOOD
            dbm >= -70 -> FAIR
            else -> WEAK
        }

        fun percentFromDbm(dbm: Int?): Int {
            if (dbm == null || dbm <= -120) return 0
            return ((dbm + 100) * 2).coerceIn(0, 100)
        }
    }
}

enum class WifiBandFilter(val label: String) {
    BAND_2_4("2.4 GHz"),
    BAND_5("5 GHz"),
    BAND_6("6 GHz"),
}

data class ActiveConnectionInfo(
    val isConnected: Boolean = false,
    val hasValidatedInternet: Boolean = false,
    val transportType: String = "Offline",
    val networkName: String = "No active network",
    val isMetered: Boolean = false,
    val isVpn: Boolean = false,
    val linkDownstreamKbps: Int = 0,
    val linkUpstreamKbps: Int = 0,
    val ipAddress: String = "—",
    val gateway: String = "—",
    val dnsServers: List<String> = emptyList(),
    val interfaceName: String = "—",
    val signalDbm: Int? = null,
    val frequencyMhz: Int? = null,
    val linkSpeedMbps: Int? = null,
)

data class SpeedTestProgress(
    val phase: TestPhase = TestPhase.IDLE,
    val progressFraction: Float = 0f,
    val currentGaugeMbps: Double = 0.0,
    val downloadMbps: Double = 0.0,
    val uploadMbps: Double = 0.0,
    val pingMs: Double = 0.0,
    val jitterMs: Double = 0.0,
    val packetLossPercent: Double = 0.0,
    val bytesTransferred: Long = 0L,
    val serverLabel: String = "Cloudflare Global Edge",
    val errorMessage: String? = null,
    val liveSamplesMbps: List<Double> = emptyList(),
)

data class WifiLinkSnapshot(
    val isWifiEnabled: Boolean = false,
    val isConnected: Boolean = false,
    val hasLocationPermission: Boolean = false,
    val isLocationEnabled: Boolean = false,
    val ssid: String = "Unknown",
    val bssid: String = "—",
    val rssiDbm: Int? = null,
    val signalPercent: Int = 0,
    val quality: SignalQuality = SignalQuality.NONE,
    val frequencyMhz: Int = 0,
    val channel: Int = 0,
    val bandLabel: String = "—",
    val channelWidthMhz: Int? = null,
    val txLinkSpeedMbps: Int = 0,
    val rxLinkSpeedMbps: Int = 0,
    val maxSupportedLinkSpeedMbps: Int = 0,
    val wifiStandard: String = "—",
    val ipAddress: String = "—",
    val gateway: String = "—",
    val subnetMask: String = "—",
    val dnsServers: List<String> = emptyList(),
    val rssiHistory: List<Int> = emptyList(),
)

data class NearbyWifiNetwork(
    val ssid: String,
    val bssid: String,
    val rssiDbm: Int,
    val frequencyMhz: Int,
    val channel: Int,
    val channelWidthMhz: Int,
    val band: WifiBandFilter,
    val security: String,
    val isConnectedAp: Boolean,
)

data class DataUsageSnapshot(
    val liveRxBytesPerSec: Long = 0L,
    val liveTxBytesPerSec: Long = 0L,
    val sessionRxBytes: Long = 0L,
    val sessionTxBytes: Long = 0L,
    val totalWifiRxBytes: Long = 0L,
    val totalWifiTxBytes: Long = 0L,
    val totalMobileRxBytes: Long = 0L,
    val totalMobileTxBytes: Long = 0L,
    val rateHistoryRxKbps: List<Float> = emptyList(),
    val rateHistoryTxKbps: List<Float> = emptyList(),
)

data class ChannelRecommendation(
    val channel: Int,
    val interferenceScore: Double,
    val overlappingCount: Int,
)

object Formatters {
    fun formatBytes(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        return when {
            safe < 1024L -> "$safe B"
            safe < 1024L * 1024L -> String.format("%.1f KB", safe / 1024.0)
            safe < 1024L * 1024L * 1024L -> String.format("%.2f MB", safe / (1024.0 * 1024.0))
            else -> String.format("%.2f GB", safe / (1024.0 * 1024.0 * 1024.0))
        }
    }

    fun formatRate(bytesPerSec: Long): String {
        val safe = bytesPerSec.coerceAtLeast(0L)
        return when {
            safe < 1024L -> "$safe B/s"
            safe < 1024L * 1024L -> String.format("%.1f KB/s", safe / 1024.0)
            else -> String.format("%.2f MB/s", safe / (1024.0 * 1024.0))
        }
    }

    fun frequencyToChannel(freqMhz: Int): Int = when {
        freqMhz == 2484 -> 14
        freqMhz in 2412..2472 -> (freqMhz - 2407) / 5
        freqMhz in 5170..5825 -> (freqMhz - 5000) / 5
        freqMhz in 5955..7115 -> (freqMhz - 5950) / 5
        else -> 0
    }

    fun frequencyToBand(freqMhz: Int): WifiBandFilter? = when {
        freqMhz in 2400..2500 -> WifiBandFilter.BAND_2_4
        freqMhz in 5000..5900 -> WifiBandFilter.BAND_5
        freqMhz in 5925..7125 -> WifiBandFilter.BAND_6
        else -> null
    }

    fun bandLabel(freqMhz: Int): String = when (frequencyToBand(freqMhz)) {
        WifiBandFilter.BAND_2_4 -> "2.4 GHz"
        WifiBandFilter.BAND_5 -> "5 GHz"
        WifiBandFilter.BAND_6 -> "6 GHz"
        null -> "—"
    }

    fun speedRating(downloadMbps: Double, pingMs: Double): Pair<String, String> = when {
        downloadMbps >= 200 && pingMs <= 30 -> "Ultra Fast" to "Great for 4K streaming, cloud gaming & large backups"
        downloadMbps >= 75 && pingMs <= 50 -> "Very Fast" to "Smooth HD/4K video, calls & fast downloads"
        downloadMbps >= 25 && pingMs <= 80 -> "Good" to "Reliable for streaming, browsing & video calls"
        downloadMbps >= 5 -> "Basic" to "Suitable for browsing, email & SD streaming"
        downloadMbps > 0 -> "Slow" to "May buffer on video and large downloads"
        else -> "Untested" to "Tap Start Test to measure real connection speed"
    }
}
