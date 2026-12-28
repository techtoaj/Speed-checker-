package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.SpeedTestEntity
import com.example.data.model.ActiveConnectionInfo
import com.example.data.model.Formatters
import com.example.data.model.SpeedTestProgress
import com.example.data.model.SpeedUnit
import com.example.data.model.TestPhase
import com.example.data.model.WifiLinkSnapshot
import com.example.ui.components.InstrumentCard
import com.example.ui.components.MetricPill
import com.example.ui.components.SparklineChart
import com.example.ui.components.SpeedometerGauge
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalPulseColors

@Composable
fun SpeedScreen(
    connectionInfo: ActiveConnectionInfo,
    wifiSnapshot: WifiLinkSnapshot,
    progress: SpeedTestProgress,
    lastResult: SpeedTestEntity?,
    speedUnit: SpeedUnit,
    onStartOrStopClick: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pulseColors = LocalPulseColors.current
    val isRunning = progress.phase == TestPhase.PING ||
        progress.phase == TestPhase.DOWNLOAD ||
        progress.phase == TestPhase.UPLOAD

    val phaseLabel = when (progress.phase) {
        TestPhase.IDLE -> stringResource(R.string.phase_idle)
        TestPhase.PING -> stringResource(R.string.phase_ping)
        TestPhase.DOWNLOAD -> stringResource(R.string.phase_download)
        TestPhase.UPLOAD -> stringResource(R.string.phase_upload)
        TestPhase.COMPLETE -> stringResource(R.string.phase_complete)
        TestPhase.CANCELLED -> stringResource(R.string.phase_cancelled)
        TestPhase.ERROR -> stringResource(R.string.phase_error)
    }

    val displayDownload = when {
        progress.downloadMbps > 0.0 -> progress.downloadMbps
        progress.phase == TestPhase.IDLE && lastResult != null -> lastResult.downloadMbps
        else -> 0.0
    }
    val displayUpload = when {
        progress.uploadMbps > 0.0 -> progress.uploadMbps
        progress.phase == TestPhase.IDLE && lastResult != null -> lastResult.uploadMbps
        else -> 0.0
    }
    val displayPing = when {
        progress.pingMs > 0.0 -> progress.pingMs
        progress.phase == TestPhase.IDLE && lastResult != null -> lastResult.pingMs
        else -> 0.0
    }
    val displayJitter = when {
        progress.jitterMs > 0.0 -> progress.jitterMs
        progress.phase == TestPhase.IDLE && lastResult != null -> lastResult.jitterMs
        else -> 0.0
    }
    val displayLoss = when {
        progress.phase != TestPhase.IDLE -> progress.packetLossPercent
        lastResult != null -> lastResult.packetLossPercent
        else -> 0.0
    }

    val (dlText, dlUnit) = speedUnit.format(displayDownload)
    val (ulText, ulUnit) = speedUnit.format(displayUpload)
    val gaugeMbps = when (progress.phase) {
        TestPhase.IDLE -> 0.0
        else -> progress.currentGaugeMbps
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        pulseColors.bgTopGlow.copy(alpha = 0.72f),
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.background,
                    ),
                ),
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 12.dp, bottom = 28.dp)
                .widthIn(max = 640.dp)
                .align(Alignment.TopCenter),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isRunning -> pulseColors.download
                                    connectionInfo.isConnected -> pulseColors.excellent
                                    else -> pulseColors.weak
                                },
                            ),
                    )
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("open_settings_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = stringResource(R.string.cd_settings_button),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Active Connection Pill
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, pulseColors.cardBorder.copy(alpha = 0.7f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val connIcon = when {
                        !connectionInfo.isConnected -> Icons.Rounded.WifiOff
                        connectionInfo.transportType == "Wi-Fi" -> Icons.Rounded.Wifi
                        connectionInfo.transportType == "Cellular" -> Icons.Rounded.CellTower
                        else -> Icons.Rounded.Public
                    }
                    Icon(
                        imageVector = connIcon,
                        contentDescription = connectionInfo.transportType,
                        tint = if (connectionInfo.isConnected) pulseColors.download else pulseColors.weak,
                        modifier = Modifier.size(16.dp),
                    )
                    val connDetail = buildString {
                        append(connectionInfo.networkName)
                        if (connectionInfo.transportType == "Wi-Fi" && wifiSnapshot.rssiDbm != null) {
                            append(" • ${wifiSnapshot.rssiDbm} dBm")
                        }
                        if (connectionInfo.transportType == "Wi-Fi" && wifiSnapshot.bandLabel != "—") {
                            append(" • ${wifiSnapshot.bandLabel}")
                        }
                    }
                    Text(
                        text = connDetail,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Hero Speedometer Gauge
            SpeedometerGauge(
                speedMbps = gaugeMbps,
                phase = progress.phase,
                speedUnit = speedUnit,
                phaseLabel = phaseLabel,
                progressFraction = progress.progressFraction,
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Start / Stop Action Button
            Button(
                onClick = onStartOrStopClick,
                modifier = Modifier
                    .height(54.dp)
                    .widthIn(min = 210.dp)
                    .testTag("start_speed_test_button"),
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isRunning) pulseColors.weak else MaterialTheme.colorScheme.primary,
                    contentColor = if (isRunning) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary,
                ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp),
            ) {
                Icon(
                    imageVector = when {
                        isRunning -> Icons.Rounded.Stop
                        progress.phase == TestPhase.COMPLETE -> Icons.Rounded.Refresh
                        else -> Icons.Rounded.PlayArrow
                    },
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = when {
                        isRunning -> stringResource(R.string.action_stop_test)
                        progress.phase == TestPhase.COMPLETE -> stringResource(R.string.action_run_again)
                        else -> stringResource(R.string.action_start_test)
                    },
                    style = MaterialTheme.typography.labelLarge.copy(
                        letterSpacing = 1.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Error banner if unreachable
            AnimatedVisibility(
                visible = progress.phase == TestPhase.ERROR && progress.errorMessage != null,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = "Error",
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        Text(
                            text = progress.errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }

            // Dual Download / Upload Hero Cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SpeedResultCard(
                    label = stringResource(R.string.label_download),
                    value = if (displayDownload > 0.0) dlText else "—",
                    unit = dlUnit,
                    accent = pulseColors.download,
                    icon = Icons.Rounded.ArrowDownward,
                    isActive = progress.phase == TestPhase.DOWNLOAD,
                    modifier = Modifier.weight(1f),
                )
                SpeedResultCard(
                    label = stringResource(R.string.label_upload),
                    value = if (displayUpload > 0.0) ulText else "—",
                    unit = ulUnit,
                    accent = pulseColors.upload,
                    icon = Icons.Rounded.ArrowUpward,
                    isActive = progress.phase == TestPhase.UPLOAD,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Ping / Jitter / Loss trio
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MetricPill(
                    label = stringResource(R.string.label_ping),
                    value = if (displayPing > 0.0) String.format("%.0f", displayPing) else "—",
                    unit = "ms",
                    accent = pulseColors.ping,
                    icon = Icons.Rounded.NetworkCheck,
                    modifier = Modifier.weight(1f),
                )
                MetricPill(
                    label = stringResource(R.string.label_jitter),
                    value = if (displayJitter > 0.0) String.format("%.1f", displayJitter) else "—",
                    unit = "ms",
                    accent = pulseColors.indigo,
                    icon = Icons.Rounded.GraphicEq,
                    modifier = Modifier.weight(1f),
                )
                MetricPill(
                    label = stringResource(R.string.label_loss),
                    value = String.format("%.0f", displayLoss),
                    unit = "%",
                    accent = if (displayLoss > 0.0) pulseColors.weak else pulseColors.excellent,
                    icon = Icons.Rounded.ErrorOutline,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Live Throughput Waveform while testing
            AnimatedVisibility(
                visible = progress.liveSamplesMbps.size >= 2 && (isRunning || progress.phase == TestPhase.COMPLETE),
            ) {
                InstrumentCard(
                    modifier = Modifier.padding(bottom = 14.dp),
                    contentPadding = 16.dp,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.label_live_throughput),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (progress.bytesTransferred > 0L) {
                            Text(
                                text = Formatters.formatBytes(progress.bytesTransferred),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    SparklineChart(
                        values = progress.liveSamplesMbps.map { it.toFloat() },
                        lineColor = if (progress.phase == TestPhase.UPLOAD) pulseColors.upload else pulseColors.download,
                        minValueOverride = 0f,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(78.dp),
                    )
                }
            }

            // Connection Rating & Test Metadata Card
            val (ratingTitle, ratingDesc) = Formatters.speedRating(displayDownload, displayPing)
            InstrumentCard(contentPadding = 16.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.label_quality_rating),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = ratingTitle,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = when {
                                displayDownload >= 75 -> pulseColors.excellent
                                displayDownload >= 25 -> pulseColors.download
                                displayDownload > 0 -> pulseColors.fair
                                else -> MaterialTheme.colorScheme.onSurface
                            },
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = stringResource(R.string.label_server),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = progress.serverLabel,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = ratingDesc,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SpeedResultCard(
    label: String,
    value: String,
    unit: String,
    accent: androidx.compose.ui.graphics.Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isActive: Boolean,
    modifier: Modifier = Modifier,
) {
    val pulseColors = LocalPulseColors.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = if (isActive) accent.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isActive) 1.5.dp else 1.dp,
            color = if (isActive) accent.copy(alpha = 0.7f) else pulseColors.cardBorder.copy(alpha = 0.65f),
        ),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = accent,
                        modifier = Modifier.size(14.dp),
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 0.9.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                Text(
                    text = unit,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 3.dp),
                )
            }
        }
    }
}
