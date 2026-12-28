package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.PreferencesManager
import com.example.data.local.PulseNetDatabase
import com.example.data.local.SpeedTestEntity
import com.example.data.local.SpeedTestRepository
import com.example.data.local.UserPreferences
import com.example.data.model.ActiveConnectionInfo
import com.example.data.model.ChannelRecommendation
import com.example.data.model.DataUsageSnapshot
import com.example.data.model.NearbyWifiNetwork
import com.example.data.model.SpeedTestProgress
import com.example.data.model.SpeedUnit
import com.example.data.model.TestPhase
import com.example.data.model.WifiBandFilter
import com.example.data.model.WifiLinkSnapshot
import com.example.data.network.NetworkMonitor
import com.example.data.network.SpeedTestEngine
import com.example.data.network.WifiAnalyzerEngine
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class AppTab(val label: String) {
    SPEED("Speed"),
    WIFI("Wi-Fi"),
    DATA("Data"),
    HISTORY("History"),
}

enum class HistoryFilter(val label: String) {
    ALL("All"),
    WIFI("Wi-Fi"),
    CELLULAR("Cellular"),
}

class PulseNetViewModel(application: Application) : AndroidViewModel(application) {

    private val database = PulseNetDatabase.getInstance(application)
    private val repository = SpeedTestRepository(database.speedTestDao())
    private val preferencesManager = PreferencesManager(application)
    private val speedTestEngine = SpeedTestEngine()
    private val networkMonitor = NetworkMonitor(application)
    private val wifiEngine = WifiAnalyzerEngine(application)

    private var speedTestJob: Job? = null
    private var scanJob: Job? = null
    private var sessionBaseRx: Long = networkMonitor.currentTotalRx()
    private var sessionBaseTx: Long = networkMonitor.currentTotalTx()

    val preferences: StateFlow<UserPreferences> = preferencesManager.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    val history: StateFlow<List<SpeedTestEntity>> = repository.allTests
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedTab = MutableStateFlow(AppTab.SPEED)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val _connectionInfo = MutableStateFlow(networkMonitor.readCurrentConnectionInfo())
    val connectionInfo: StateFlow<ActiveConnectionInfo> = _connectionInfo.asStateFlow()

    private val _speedProgress = MutableStateFlow(SpeedTestProgress())
    val speedProgress: StateFlow<SpeedTestProgress> = _speedProgress.asStateFlow()

    private val _wifiSnapshot = MutableStateFlow(wifiEngine.readWifiLinkSnapshot(emptyList()))
    val wifiSnapshot: StateFlow<WifiLinkSnapshot> = _wifiSnapshot.asStateFlow()

    private val _nearbyNetworks = MutableStateFlow<List<NearbyWifiNetwork>>(emptyList())
    val nearbyNetworks: StateFlow<List<NearbyWifiNetwork>> = _nearbyNetworks.asStateFlow()

    private val _selectedBand = MutableStateFlow(WifiBandFilter.BAND_2_4)
    val selectedBand: StateFlow<WifiBandFilter> = _selectedBand.asStateFlow()

    private val _isScanningWifi = MutableStateFlow(false)
    val isScanningWifi: StateFlow<Boolean> = _isScanningWifi.asStateFlow()

    private val _scanNotice = MutableStateFlow<String?>(null)
    val scanNotice: StateFlow<String?> = _scanNotice.asStateFlow()

    private val _channelRecommendation = MutableStateFlow<ChannelRecommendation?>(null)
    val channelRecommendation: StateFlow<ChannelRecommendation?> = _channelRecommendation.asStateFlow()

    private val _dataUsage = MutableStateFlow(DataUsageSnapshot())
    val dataUsage: StateFlow<DataUsageSnapshot> = _dataUsage.asStateFlow()

    private val _historyFilter = MutableStateFlow(HistoryFilter.ALL)
    val historyFilter: StateFlow<HistoryFilter> = _historyFilter.asStateFlow()

    private val _showSettings = MutableStateFlow(false)
    val showSettings: StateFlow<Boolean> = _showSettings.asStateFlow()

    init {
        viewModelScope.launch {
            networkMonitor.observeConnectionInfo().collect { info ->
                _connectionInfo.value = info
            }
        }

        viewModelScope.launch {
            networkMonitor.observeDataUsage(
                sessionBaseRx = { sessionBaseRx },
                sessionBaseTx = { sessionBaseTx },
            ).collect { usage ->
                _dataUsage.value = usage
            }
        }

        viewModelScope.launch {
            while (isActive) {
                val updated = wifiEngine.readWifiLinkSnapshot(_wifiSnapshot.value.rssiHistory)
                _wifiSnapshot.value = updated
                delay(1_000L)
            }
        }

        viewModelScope.launch {
            wifiEngine.observeScanUpdates { _wifiSnapshot.value.bssid }.collect { list ->
                _nearbyNetworks.value = list
                _isScanningWifi.value = false
                recomputeRecommendation()
            }
        }
    }

    fun selectTab(tab: AppTab) {
        _selectedTab.value = tab
    }

    fun setShowSettings(visible: Boolean) {
        _showSettings.value = visible
    }

    fun selectBand(band: WifiBandFilter) {
        _selectedBand.value = band
        recomputeRecommendation()
    }

    fun setHistoryFilter(filter: HistoryFilter) {
        _historyFilter.value = filter
    }

    fun onLocationPermissionResult() {
        _wifiSnapshot.value = wifiEngine.readWifiLinkSnapshot(_wifiSnapshot.value.rssiHistory)
        _connectionInfo.value = networkMonitor.readCurrentConnectionInfo()
        if (wifiEngine.hasLocationPermission()) {
            triggerWifiScan()
        }
    }

    fun triggerWifiScan() {
        if (!wifiEngine.hasLocationPermission()) {
            _scanNotice.value = "Grant location access to scan nearby Wi-Fi networks."
            return
        }
        if (!_wifiSnapshot.value.isWifiEnabled) {
            _scanNotice.value = "Turn on Wi-Fi to scan channels."
            return
        }
        _scanNotice.value = null
        _isScanningWifi.value = true
        val started = wifiEngine.triggerScan()
        if (!started) {
            _scanNotice.value = "Scan throttled by Android (max 4 scans / 2 min). Showing latest cached results."
        }
        // Always refresh cached results right away and stop spinner after brief delay
        val latest = wifiEngine.readNearbyNetworks(_wifiSnapshot.value.bssid)
        _nearbyNetworks.value = latest
        recomputeRecommendation()
        scanJob?.cancel()
        scanJob = viewModelScope.launch {
            delay(2_200L)
            _isScanningWifi.value = false
        }
    }

    fun dismissScanNotice() {
        _scanNotice.value = null
    }

    fun startOrStopSpeedTest() {
        val currentPhase = _speedProgress.value.phase
        if (currentPhase == TestPhase.PING || currentPhase == TestPhase.DOWNLOAD || currentPhase == TestPhase.UPLOAD) {
            stopSpeedTest()
            return
        }

        val currentConn = networkMonitor.readCurrentConnectionInfo()
        _connectionInfo.value = currentConn
        if (!currentConn.isConnected) {
            _speedProgress.value = SpeedTestProgress(
                phase = TestPhase.ERROR,
                errorMessage = "No active internet connection detected. Connect to Wi-Fi or mobile data.",
            )
            return
        }

        speedTestJob?.cancel()
        speedTestJob = viewModelScope.launch {
            val wifiNow = _wifiSnapshot.value
            speedTestEngine.runSpeedTest().collect { progress ->
                _speedProgress.value = progress
                if (progress.phase == TestPhase.COMPLETE) {
                    val connSnapshot = networkMonitor.readCurrentConnectionInfo()
                    repository.saveTest(
                        SpeedTestEntity(
                            timestamp = System.currentTimeMillis(),
                            downloadMbps = progress.downloadMbps,
                            uploadMbps = progress.uploadMbps,
                            pingMs = progress.pingMs,
                            jitterMs = progress.jitterMs,
                            packetLossPercent = progress.packetLossPercent,
                            connectionType = connSnapshot.transportType,
                            networkName = connSnapshot.networkName,
                            signalDbm = connSnapshot.signalDbm ?: wifiNow.rssiDbm,
                            frequencyMhz = connSnapshot.frequencyMhz ?: wifiNow.frequencyMhz.takeIf { it > 0 },
                            linkSpeedMbps = connSnapshot.linkSpeedMbps ?: wifiNow.txLinkSpeedMbps.takeIf { it > 0 },
                            serverLabel = progress.serverLabel,
                            ipAddress = connSnapshot.ipAddress,
                        )
                    )
                }
            }
        }
    }

    fun stopSpeedTest() {
        speedTestJob?.cancel()
        speedTestJob = null
        _speedProgress.update {
            it.copy(
                phase = TestPhase.CANCELLED,
                currentGaugeMbps = 0.0,
            )
        }
    }

    fun resetSessionData() {
        sessionBaseRx = networkMonitor.currentTotalRx()
        sessionBaseTx = networkMonitor.currentTotalTx()
        _dataUsage.update { it.copy(sessionRxBytes = 0L, sessionTxBytes = 0L) }
    }

    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch { repository.deleteById(id) }
    }

    fun clearAllHistory() {
        viewModelScope.launch { repository.clearAll() }
    }

    fun setSpeedUnit(unit: SpeedUnit) {
        viewModelScope.launch { preferencesManager.setSpeedUnit(unit) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesManager.setThemeMode(mode) }
    }

    fun setMonthlyMobileCapGb(capGb: Double) {
        viewModelScope.launch { preferencesManager.setMonthlyMobileCapGb(capGb) }
    }

    private fun recomputeRecommendation() {
        _channelRecommendation.value = wifiEngine.recommendBestChannel(
            networks = _nearbyNetworks.value,
            band = _selectedBand.value,
        )
    }
}
