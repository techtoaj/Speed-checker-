package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.DataUsage
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SettingsEthernet
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ActiveConnectionInfo
import com.example.data.model.DataUsageSnapshot
import com.example.data.model.Formatters
import com.example.ui.components.InstrumentCard
import com.example.ui.components.SparklineChart
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalPulseColors

@Composable
fun DataScreen(
    dataUsage: DataUsageSnapshot,
    connectionInfo: ActiveConnectionInfo,
    monthlyMobileCapGb: Double,
    onResetSession: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pulseColors = LocalPulseColors.current

    val wifiTotal = dataUsage.totalWifiRxBytes + dataUsage.totalWifiTxBytes
    val mobileTotal = dataUsage.totalMobileRxBytes + dataUsage.totalMobileTxBytes
    val combinedTotal = (wifiTotal + mobileTotal).coerceAtLeast(1L)
    val wifiShare = (wifiTotal.toFloat() / combinedTotal.toFloat()).coerceIn(0f, 1f)

    val capBytes = (monthlyMobileCapGb * 1024.0 * 1024.0 * 1024.0).coerceAtLeast(1.0)
    val capRatio = (mobileTotal.toDouble() / capBytes).toFloat().coerceIn(0f, 1f)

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
            Text(
                text = stringResource(R.string.data_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )

            // Live Interface Throughput Card
            InstrumentCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.data_live_rate),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = (if (connectionInfo.isConnected) pulseColors.excellent else pulseColors.weak).copy(alpha = 0.16f),
                    ) {
                        Text(
                            text = if (connectionInfo.isConnected) connectionInfo.transportType else "Offline",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (connectionInfo.isConnected) pulseColors.excellent else pulseColors.weak,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    RateBadge(
                        label = "RX DOWNLOAD",
                        value = Formatters.formatRate(dataUsage.liveRxBytesPerSec),
                        color = pulseColors.download,
                        icon = Icons.Rounded.ArrowDownward,
                        modifier = Modifier.weight(1f),
                    )
                    RateBadge(
                        label = "TX UPLOAD",
                        value = Formatters.formatRate(dataUsage.liveTxBytesPerSec),
                        color = pulseColors.upload,
                        icon = Icons.Rounded.ArrowUpward,
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (dataUsage.rateHistoryRxKbps.size >= 2) {
                    SparklineChart(
                        values = dataUsage.rateHistoryRxKbps,
                        lineColor = pulseColors.download,
                        secondaryValues = dataUsage.rateHistoryTxKbps,
                        secondaryColor = pulseColors.upload,
                        minValueOverride = 0f,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(92.dp),
                    )
                } else {
                    Text(
                        text = "Sampling live interface bytes/sec…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Session Data Counter
            InstrumentCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DataUsage,
                            contentDescription = null,
                            tint = pulseColors.indigo,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.data_session_usage),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    TextButton(
                        onClick = onResetSession,
                        modifier = Modifier.testTag("reset_session_data_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.size(4.dp))
                        Text(stringResource(R.string.data_reset_session))
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                val sessionTotal = dataUsage.sessionRxBytes + dataUsage.sessionTxBytes
                Text(
                    text = Formatters.formatBytes(sessionTotal),
                    style = MaterialTheme.typography.displayMedium.copy(fontFamily = JetBrainsMonoFamily),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(pulseColors.download))
                        Text(
                            text = "Received: ${Formatters.formatBytes(dataUsage.sessionRxBytes)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(pulseColors.upload))
                        Text(
                            text = "Sent: ${Formatters.formatBytes(dataUsage.sessionTxBytes)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Total Since Boot Split Bar
            InstrumentCard {
                Text(
                    text = stringResource(R.string.data_device_totals),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(12.dp))

                // Split bar
                val trackColor = pulseColors.gaugeTrack
                val wifiColor = pulseColors.download
                val mobileColor = pulseColors.upload
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .clip(RoundedCornerShape(50)),
                ) {
                    drawRoundRect(
                        color = trackColor,
                        size = size,
                        cornerRadius = CornerRadius(size.height / 2, size.height / 2),
                    )
                    if (wifiTotal > 0L) {
                        drawRect(
                            color = wifiColor,
                            size = Size(size.width * wifiShare, size.height),
                        )
                    }
                    if (mobileTotal > 0L) {
                        drawRect(
                            color = mobileColor,
                            topLeft = Offset(size.width * wifiShare, 0f),
                            size = Size(size.width * (1f - wifiShare), size.height),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Wifi,
                                    contentDescription = null,
                                    tint = wifiColor,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = stringResource(R.string.data_wifi_label),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = Formatters.formatBytes(wifiTotal),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "↓ ${Formatters.formatBytes(dataUsage.totalWifiRxBytes)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CellTower,
                                    contentDescription = null,
                                    tint = mobileColor,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = stringResource(R.string.data_mobile_label),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = Formatters.formatBytes(mobileTotal),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "↓ ${Formatters.formatBytes(dataUsage.totalMobileRxBytes)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Mobile Allowance Alert Tracker
            InstrumentCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.data_allowance_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    TextButton(onClick = onOpenSettings) {
                        Text(stringResource(R.string.data_edit_cap))
                    }
                }
                LinearProgressIndicator(
                    progress = { capRatio },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(50)),
                    color = when {
                        capRatio >= 0.9f -> pulseColors.weak
                        capRatio >= 0.7f -> pulseColors.fair
                        else -> pulseColors.upload
                    },
                    trackColor = pulseColors.gaugeTrack,
                    strokeCap = StrokeCap.Round,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "${Formatters.formatBytes(mobileTotal)} used since boot",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = String.format("%.0f GB cap", monthlyMobileCapGb),
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            // Active Interface Diagnostics
            InstrumentCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SettingsEthernet,
                        contentDescription = null,
                        tint = pulseColors.download,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(R.string.data_network_info),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                DiagnosticRow("Transport", connectionInfo.transportType)
                DiagnosticRow("Interface", connectionInfo.interfaceName)
                DiagnosticRow("Metered", if (connectionInfo.isMetered) "Yes" else "No")
                DiagnosticRow("Internet Validated", if (connectionInfo.hasValidatedInternet) "Yes" else "No")
                if (connectionInfo.isVpn) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "VPN Tunnel",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = pulseColors.excellent,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "Active",
                                style = MaterialTheme.typography.labelMedium,
                                color = pulseColors.excellent,
                            )
                        }
                    }
                }
                DiagnosticRow("IP Address", connectionInfo.ipAddress)
                DiagnosticRow("Gateway", connectionInfo.gateway)
                DiagnosticRow(
                    "Est. Capacity (Down/Up)",
                    if (connectionInfo.linkDownstreamKbps > 0) {
                        "${connectionInfo.linkDownstreamKbps / 1000} / ${connectionInfo.linkUpstreamKbps / 1000} Mbps"
                    } else "—",
                )
            }
        }
    }
}

@Composable
private fun RateBadge(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = color,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
            ),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
