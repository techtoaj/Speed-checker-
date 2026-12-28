package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DataUsage
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.rounded.DataUsage
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.AppTab
import com.example.ui.PulseNetViewModel
import com.example.ui.components.SettingsSheet
import com.example.ui.screens.DataScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.SpeedScreen
import com.example.ui.screens.WifiScreen
import com.example.ui.theme.PulseNetTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: PulseNetViewModel = viewModel()
            val preferences by viewModel.preferences.collectAsStateWithLifecycle()

            PulseNetTheme(themeMode = preferences.themeMode) {
                PulseNetApp(viewModel = viewModel)
            }
        }
    }
}

private data class NavDestination(
    val tab: AppTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val Destinations = listOf(
    NavDestination(AppTab.SPEED, R.string.nav_speed, Icons.Rounded.Speed, Icons.Outlined.Speed, "nav_speed"),
    NavDestination(AppTab.WIFI, R.string.nav_wifi, Icons.Rounded.Wifi, Icons.Outlined.Wifi, "nav_wifi"),
    NavDestination(AppTab.DATA, R.string.nav_data, Icons.Rounded.DataUsage, Icons.Outlined.DataUsage, "nav_data"),
    NavDestination(AppTab.HISTORY, R.string.nav_history, Icons.Rounded.History, Icons.Outlined.History, "nav_history"),
)

@Composable
private fun PulseNetApp(viewModel: PulseNetViewModel) {
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val connectionInfo by viewModel.connectionInfo.collectAsStateWithLifecycle()
    val speedProgress by viewModel.speedProgress.collectAsStateWithLifecycle()
    val wifiSnapshot by viewModel.wifiSnapshot.collectAsStateWithLifecycle()
    val nearbyNetworks by viewModel.nearbyNetworks.collectAsStateWithLifecycle()
    val selectedBand by viewModel.selectedBand.collectAsStateWithLifecycle()
    val isScanningWifi by viewModel.isScanningWifi.collectAsStateWithLifecycle()
    val scanNotice by viewModel.scanNotice.collectAsStateWithLifecycle()
    val recommendation by viewModel.channelRecommendation.collectAsStateWithLifecycle()
    val dataUsage by viewModel.dataUsage.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val historyFilter by viewModel.historyFilter.collectAsStateWithLifecycle()
    val showSettings by viewModel.showSettings.collectAsStateWithLifecycle()

    if (selectedTab != AppTab.SPEED) {
        BackHandler { viewModel.selectTab(AppTab.SPEED) }
    }

    if (showSettings) {
        SettingsSheet(
            preferences = preferences,
            onSpeedUnitChange = viewModel::setSpeedUnit,
            onThemeModeChange = viewModel::setThemeMode,
            onMobileCapChange = viewModel::setMonthlyMobileCapGb,
            onDismiss = { viewModel.setShowSettings(false) },
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 840.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp,
                    ) {
                        Destinations.forEach { dest ->
                            val isSelected = selectedTab == dest.tab
                            val label = stringResource(dest.labelRes)
                            NavigationBarItem(
                                selected = isSelected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (isSelected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = label,
                                    )
                                },
                                label = { Text(label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        Destinations.forEach { dest ->
                            val isSelected = selectedTab == dest.tab
                            val label = stringResource(dest.labelRes)
                            NavigationRailItem(
                                selected = isSelected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (isSelected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = label,
                                    )
                                },
                                label = { Text(label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    Crossfade(
                        targetState = selectedTab,
                        animationSpec = tween(durationMillis = 180),
                        label = "tab_crossfade",
                    ) { tab ->
                        when (tab) {
                            AppTab.SPEED -> SpeedScreen(
                                connectionInfo = connectionInfo,
                                wifiSnapshot = wifiSnapshot,
                                progress = speedProgress,
                                lastResult = history.firstOrNull(),
                                speedUnit = preferences.speedUnit,
                                onStartOrStopClick = viewModel::startOrStopSpeedTest,
                                onOpenSettings = { viewModel.setShowSettings(true) },
                            )
                            AppTab.WIFI -> WifiScreen(
                                snapshot = wifiSnapshot,
                                nearbyNetworks = nearbyNetworks,
                                selectedBand = selectedBand,
                                isScanning = isScanningWifi,
                                scanNotice = scanNotice,
                                recommendation = recommendation,
                                onSelectBand = viewModel::selectBand,
                                onScanClick = viewModel::triggerWifiScan,
                                onDismissNotice = viewModel::dismissScanNotice,
                                onPermissionResult = viewModel::onLocationPermissionResult,
                            )
                            AppTab.DATA -> DataScreen(
                                dataUsage = dataUsage,
                                connectionInfo = connectionInfo,
                                monthlyMobileCapGb = preferences.monthlyMobileCapGb,
                                onResetSession = viewModel::resetSessionData,
                                onOpenSettings = { viewModel.setShowSettings(true) },
                            )
                            AppTab.HISTORY -> HistoryScreen(
                                allTests = history,
                                filter = historyFilter,
                                speedUnit = preferences.speedUnit,
                                onFilterChange = viewModel::setHistoryFilter,
                                onDeleteItem = viewModel::deleteHistoryItem,
                                onClearAll = viewModel::clearAllHistory,
                                onRunTestClick = {
                                    viewModel.selectTab(AppTab.SPEED)
                                    viewModel.startOrStopSpeedTest()
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
