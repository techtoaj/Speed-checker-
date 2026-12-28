package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ChannelRecommendation
import com.example.data.model.NearbyWifiNetwork
import com.example.data.model.SignalQuality
import com.example.data.model.WifiBandFilter
import com.example.data.model.WifiLinkSnapshot
import com.example.ui.components.ChannelSpectrumChart
import com.example.ui.components.InstrumentCard
import com.example.ui.components.SignalBarsIndicator
import com.example.ui.components.SparklineChart
import com.example.ui.components.WifiSignalArcMeter
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalPulseColors

@Composable
fun WifiScreen(
    snapshot: WifiLinkSnapshot,
    nearbyNetworks: List<NearbyWifiNetwork>,
    selectedBand: WifiBandFilter,
    isScanning: Boolean,
    scanNotice: String?,
    recommendation: ChannelRecommendation?,
    onSelectBand: (WifiBandFilter) -> Unit,
    onScanClick: () -> Unit,
    onDismissNotice: () -> Unit,
    onPermissionResult: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val pulseColors = LocalPulseColors.current

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { _ ->
        onPermissionResult()
    }

    val filteredNetworks = nearbyNetworks.filter { it.band == selectedBand }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 14.dp, bottom = 28.dp)
                .widthIn(max = 640.dp)
                .align(Alignment.TopCenter),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Top Title + Scan Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.wifi_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                OutlinedButton(
                    onClick = {
                        if (!snapshot.hasLocationPermission) {
                            permissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                ),
                            )
                        } else {
                            onScanClick()
                        }
                    },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("wifi_scan_button"),
                    shape = RoundedCornerShape(50),
                ) {
                    if (isScanning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(
                        if (isScanning) stringResource(R.string.wifi_scanning)
                        else stringResource(R.string.wifi_scan_action),
                    )
                }
            }

            // Location Permission Rationale Card
            if (!snapshot.hasLocationPermission) {
                InstrumentCard(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = stringResource(R.string.wifi_permission_title),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.wifi_permission_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = {
                            permissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                ),
                            )
                        },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("grant_location_button"),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text(stringResource(R.string.wifi_permission_grant))
                    }
                }
            }

            // Wi-Fi Disabled Banner
            if (!snapshot.isWifiEnabled) {
                InstrumentCard(
                    containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                    borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.4f),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WifiOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                        )
                        Text(
                            text = stringResource(R.string.wifi_disabled_title),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.wifi_disabled_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS))
                            }
                        },
                        modifier = Modifier.height(48.dp),
                    ) {
                        Text(stringResource(R.string.wifi_open_settings))
                    }
                }
            }

            // Hero Connected Signal Card
            InstrumentCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = snapshot.ssid,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "BSSID ${snapshot.bssid}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (snapshot.wifiStandard != "—") {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Text(
                                text = snapshot.wifiStandard.substringBefore(" ("),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    WifiSignalArcMeter(
                        rssiDbm = snapshot.rssiDbm,
                        signalPercent = snapshot.signalPercent,
                        quality = snapshot.quality,
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    MiniStat("BAND", snapshot.bandLabel)
                    MiniStat(
                        "CHANNEL",
                        if (snapshot.channel > 0) "Ch ${snapshot.channel}" else "—",
                    )
                    MiniStat(
                        "FREQ",
                        if (snapshot.frequencyMhz > 0) "${snapshot.frequencyMhz} MHz" else "—",
                    )
                    MiniStat(
                        "WIDTH",
                        snapshot.channelWidthMhz?.let { "$it MHz" } ?: "—",
                    )
                }
            }

            // Signal Stability Timeline (60s)
            InstrumentCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.wifi_signal_stability),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (snapshot.rssiHistory.isNotEmpty()) {
                        val minDbm = snapshot.rssiHistory.minOrNull() ?: 0
                        val maxDbm = snapshot.rssiHistory.maxOrNull() ?: 0
                        Text(
                            text = "$minDbm .. $maxDbm dBm",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                if (snapshot.rssiHistory.size >= 2) {
                    val signalColor = when (snapshot.quality) {
                        SignalQuality.EXCELLENT -> pulseColors.excellent
                        SignalQuality.GOOD -> pulseColors.good
                        SignalQuality.FAIR -> pulseColors.fair
                        SignalQuality.WEAK -> pulseColors.weak
                        SignalQuality.NONE -> MaterialTheme.colorScheme.primary
                    }
                    SparklineChart(
                        values = snapshot.rssiHistory.map { it.toFloat() },
                        lineColor = signalColor,
                        minValueOverride = -100f,
                        maxValueOverride = -30f,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(86.dp),
                    )
                } else {
                    Text(
                        text = if (snapshot.isConnected) "Collecting live RSSI samples…" else "Connect to Wi-Fi to plot live signal stability.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Scan Notice Banner (if throttled)
            if (scanNotice != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = scanNotice,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = onDismissNotice) {
                            Text("OK")
                        }
                    }
                }
            }

            // Channel Congestion Analyzer Card
            InstrumentCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.wifi_channel_spectrum),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (recommendation != null) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = pulseColors.excellent.copy(alpha = 0.16f),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = pulseColors.excellent,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "${stringResource(R.string.wifi_best_channel)}: ${recommendation.channel}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = pulseColors.excellent,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WifiBandFilter.entries.forEach { band ->
                        val count = nearbyNetworks.count { it.band == band }
                        FilterChip(
                            selected = selectedBand == band,
                            onClick = { onSelectBand(band) },
                            label = { Text("${band.label} ($count)") },
                            modifier = Modifier.testTag("band_chip_${band.name.lowercase()}"),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (filteredNetworks.isNotEmpty()) {
                    ChannelSpectrumChart(
                        networks = nearbyNetworks,
                        band = selectedBand,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(168.dp),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(92.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (!snapshot.hasLocationPermission) {
                                "Location permission required for nearby channel scan."
                            } else {
                                stringResource(R.string.wifi_empty_scan)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Nearby Access Points List
            if (filteredNetworks.isNotEmpty()) {
                InstrumentCard {
                    Text(
                        text = "${stringResource(R.string.wifi_nearby_networks)} (${filteredNetworks.size})",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    filteredNetworks.forEachIndexed { idx, ap ->
                        NearbyNetworkRow(network = ap)
                        if (idx != filteredNetworks.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 8.dp),
                                color = pulseColors.cardBorder.copy(alpha = 0.4f),
                            )
                        }
                    }
                }
            }

            // Link Diagnostics
            InstrumentCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Router,
                        contentDescription = null,
                        tint = pulseColors.download,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(R.string.wifi_connection_details),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                DiagnosticRow("Link Speed (Rx / Tx)", if (snapshot.rxLinkSpeedMbps > 0 || snapshot.txLinkSpeedMbps > 0) "${snapshot.rxLinkSpeedMbps} / ${snapshot.txLinkSpeedMbps} Mbps" else "—")
                if (snapshot.maxSupportedLinkSpeedMbps > 0) {
                    DiagnosticRow("Max Supported", "${snapshot.maxSupportedLinkSpeedMbps} Mbps")
                }
                DiagnosticRow("Standard", snapshot.wifiStandard)
                DiagnosticRow("IPv4 Address", snapshot.ipAddress)
                DiagnosticRow("Gateway", snapshot.gateway)
                DiagnosticRow("Subnet Mask", snapshot.subnetMask)
                DiagnosticRow(
                    "DNS Servers",
                    if (snapshot.dnsServers.isNotEmpty()) snapshot.dnsServers.joinToString(", ") else "—",
                )
            }
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.SemiBold,
            ),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun NearbyNetworkRow(network: NearbyWifiNetwork) {
    val pulseColors = LocalPulseColors.current
    val quality = SignalQuality.fromDbm(network.rssiDbm)
    val signalColor = when (quality) {
        SignalQuality.EXCELLENT -> pulseColors.excellent
        SignalQuality.GOOD -> pulseColors.good
        SignalQuality.FAIR -> pulseColors.fair
        SignalQuality.WEAK -> pulseColors.weak
        SignalQuality.NONE -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SignalBarsIndicator(rssiDbm = network.rssiDbm, color = signalColor)
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = network.ssid,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (network.isConnectedAp) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = pulseColors.excellent.copy(alpha = 0.16f),
                    ) {
                        Text(
                            text = "Connected",
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = pulseColors.excellent,
                        )
                    }
                }
            }
            Text(
                text = "Ch ${network.channel} • ${network.channelWidthMhz} MHz • ${network.frequencyMhz} MHz",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = "${network.rssiDbm} dBm",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                ),
                color = signalColor,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Icon(
                    imageVector = if (network.security == "Open") Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                    contentDescription = network.security,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(12.dp),
                )
                Text(
                    text = network.security,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
internal fun DiagnosticRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
