package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.NearbyWifiNetwork
import com.example.data.model.SignalQuality
import com.example.data.model.SpeedUnit
import com.example.data.model.TestPhase
import com.example.data.model.WifiBandFilter
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalPulseColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.sin

private val SPEED_TICKS = listOf(0.0, 5.0, 10.0, 25.0, 50.0, 100.0, 250.0, 500.0, 1000.0)

/** Maps Mbps onto [0f, 1f] using a smooth log-like curve so both 10 Mbps and 900 Mbps read clearly. */
private fun speedToFraction(mbps: Double): Float {
    if (mbps <= 0.0) return 0f
    val clamped = mbps.coerceIn(0.0, 1000.0)
    // Piecewise anchor mapping matching SPEED_TICKS uniformly around the arc
    val anchors = SPEED_TICKS
    val segCount = anchors.size - 1
    for (i in 0 until segCount) {
        val lo = anchors[i]
        val hi = anchors[i + 1]
        if (clamped <= hi) {
            val local = ((clamped - lo) / (hi - lo)).toFloat()
            return (i + local) / segCount
        }
    }
    return 1f
}

@Composable
fun InstrumentCard(
    modifier: Modifier = Modifier,
    contentPadding: Dp = 18.dp,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = LocalPulseColors.current.cardBorder,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor.copy(alpha = 0.65f)),
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content,
        )
    }
}

@Composable
fun SpeedometerGauge(
    speedMbps: Double,
    phase: TestPhase,
    speedUnit: SpeedUnit,
    phaseLabel: String,
    progressFraction: Float,
    modifier: Modifier = Modifier,
) {
    val pulseColors = LocalPulseColors.current
    val isTesting = phase == TestPhase.PING || phase == TestPhase.DOWNLOAD || phase == TestPhase.UPLOAD
    val accentColor = when (phase) {
        TestPhase.UPLOAD -> pulseColors.upload
        TestPhase.PING -> pulseColors.ping
        TestPhase.ERROR -> pulseColors.weak
        else -> pulseColors.download
    }

    val targetFrac = when (phase) {
        TestPhase.PING -> (0.08f + progressFraction * 0.4f).coerceIn(0f, 0.2f)
        TestPhase.IDLE, TestPhase.CANCELLED, TestPhase.ERROR -> 0f
        else -> speedToFraction(speedMbps)
    }
    val animatedFrac by animateFloatAsState(
        targetValue = targetFrac,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessLow,
        ),
        label = "gauge_fraction",
    )

    val infiniteTransition = rememberInfiniteTransition(label = "radar_pulse")
    val radarAlpha by infiniteTransition.animateFloat(
        initialValue = 0.10f,
        targetValue = 0.34f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "radar_alpha",
    )

    val (displayValue, unitText) = speedUnit.format(speedMbps)
    val trackColor = pulseColors.gaugeTrack
    val onSurface = MaterialTheme.colorScheme.onSurface
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = modifier
            .size(286.dp)
            .semantics {
                contentDescription = "Speed gauge showing $displayValue $unitText, $phaseLabel"
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 18.dp.toPx()
            val inset = strokeWidth / 2f + 22.dp.toPx()
            val arcDiameter = size.minDimension - inset * 2
            val arcTopLeft = Offset((size.width - arcDiameter) / 2f, (size.height - arcDiameter) / 2f)
            val arcSize = Size(arcDiameter, arcDiameter)
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = arcDiameter / 2f
            val startAngle = 145f
            val sweepTotal = 250f

            // Subtle pulsing outer radar ring when running
            if (isTesting) {
                drawArc(
                    color = accentColor.copy(alpha = radarAlpha),
                    startAngle = startAngle,
                    sweepAngle = sweepTotal,
                    useCenter = false,
                    topLeft = Offset(arcTopLeft.x - 12.dp.toPx(), arcTopLeft.y - 12.dp.toPx()),
                    size = Size(arcDiameter + 24.dp.toPx(), arcDiameter + 24.dp.toPx()),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                )
            }

            // Outer tick ring & numeric scale labels
            val tickPaint = android.graphics.Paint().apply {
                color = mutedColor.copy(alpha = 0.78f).toArgb()
                textSize = 10.sp.toPx()
                textAlign = android.graphics.Paint.Align.CENTER
                isAntiAlias = true
            }
            val majorCount = SPEED_TICKS.size - 1
            for (i in 0..(majorCount * 4)) {
                val frac = i.toFloat() / (majorCount * 4)
                val angleDeg = startAngle + sweepTotal * frac
                val angleRad = Math.toRadians(angleDeg.toDouble())
                val isMajor = i % 4 == 0
                val innerR = radius + (if (isMajor) 14.dp.toPx() else 15.dp.toPx())
                val outerR = radius + (if (isMajor) 23.dp.toPx() else 19.dp.toPx())
                val isLit = frac <= animatedFrac && animatedFrac > 0.01f
                drawLine(
                    color = if (isLit) accentColor else mutedColor.copy(alpha = if (isMajor) 0.5f else 0.25f),
                    start = Offset(
                        center.x + (innerR * cos(angleRad)).toFloat(),
                        center.y + (innerR * sin(angleRad)).toFloat(),
                    ),
                    end = Offset(
                        center.x + (outerR * cos(angleRad)).toFloat(),
                        center.y + (outerR * sin(angleRad)).toFloat(),
                    ),
                    strokeWidth = if (isMajor) 2.2.dp.toPx() else 1.2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                if (isMajor) {
                    val labelR = radius - 22.dp.toPx()
                    val tickVal = SPEED_TICKS[i / 4]
                    val label = if (tickVal >= 1000.0) "1G" else tickVal.toInt().toString()
                    drawContext.canvas.nativeCanvas.drawText(
                        label,
                        center.x + (labelR * cos(angleRad)).toFloat(),
                        center.y + (labelR * sin(angleRad)).toFloat() + 3.5.dp.toPx(),
                        tickPaint,
                    )
                }
            }

            // Base arc track
            drawArc(
                color = trackColor,
                startAngle = startAngle,
                sweepAngle = sweepTotal,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
            )

            // Active glowing gradient arc
            if (animatedFrac > 0.005f) {
                val activeSweep = sweepTotal * animatedFrac
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.45f),
                            accentColor,
                            if (phase == TestPhase.UPLOAD) pulseColors.excellent else pulseColors.upload,
                            accentColor,
                        ),
                        center = center,
                    ),
                    startAngle = startAngle,
                    sweepAngle = activeSweep,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )

                // Soft glowing indicator dot at the tip of the sweep
                val tipRad = Math.toRadians((startAngle + activeSweep).toDouble())
                val tipPos = Offset(
                    center.x + (radius * cos(tipRad)).toFloat(),
                    center.y + (radius * sin(tipRad)).toFloat(),
                )
                drawCircle(
                    color = accentColor.copy(alpha = 0.35f),
                    radius = 12.dp.toPx(),
                    center = tipPos,
                )
                drawCircle(
                    color = Color.White,
                    radius = 4.5.dp.toPx(),
                    center = tipPos,
                )
            }

            // Inner progress ring underneath readout
            val innerArcDiameter = arcDiameter - 74.dp.toPx()
            val innerTopLeft = Offset((size.width - innerArcDiameter) / 2f, (size.height - innerArcDiameter) / 2f)
            drawArc(
                color = onSurface.copy(alpha = 0.06f),
                startAngle = startAngle,
                sweepAngle = sweepTotal,
                useCenter = false,
                topLeft = innerTopLeft,
                size = Size(innerArcDiameter, innerArcDiameter),
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
            )
            if (isTesting && progressFraction > 0f) {
                drawArc(
                    color = accentColor.copy(alpha = 0.65f),
                    startAngle = startAngle,
                    sweepAngle = sweepTotal * progressFraction.coerceIn(0f, 1f),
                    useCenter = false,
                    topLeft = innerTopLeft,
                    size = Size(innerArcDiameter, innerArcDiameter),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                )
            }
        }

        // Center Telemetry Readout
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(top = 8.dp),
        ) {
            Text(
                text = phaseLabel.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    letterSpacing = 1.2.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = if (isTesting) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (phase == TestPhase.PING) "•••" else displayValue,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 44.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            Text(
                text = if (phase == TestPhase.PING) "latency" else unitText,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun SparklineChart(
    values: List<Float>,
    lineColor: Color,
    modifier: Modifier = Modifier,
    secondaryValues: List<Float>? = null,
    secondaryColor: Color = LocalPulseColors.current.upload,
    minValueOverride: Float? = null,
    maxValueOverride: Float? = null,
    showGrid: Boolean = true,
) {
    val gridColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    Canvas(modifier = modifier) {
        if (showGrid) {
            val rows = 3
            for (i in 0..rows) {
                val y = size.height * (i.toFloat() / rows)
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 8f)),
                )
            }
        }
        val combined = if (secondaryValues != null) values + secondaryValues else values
        if (combined.size < 2) return@Canvas

        val rawMin = minValueOverride ?: (combined.minOrNull() ?: 0f)
        val rawMax = maxValueOverride ?: max(combined.maxOrNull() ?: 1f, rawMin + 1f)
        val range = (rawMax - rawMin).coerceAtLeast(1f)

        fun drawSeries(series: List<Float>, color: Color, fillArea: Boolean) {
            if (series.size < 2) return
            val stepX = size.width / (series.size - 1).coerceAtLeast(1)
            val linePath = Path()
            val fillPath = Path()

            series.forEachIndexed { idx, v ->
                val x = idx * stepX
                val norm = ((v - rawMin) / range).coerceIn(0f, 1f)
                val y = size.height - norm * (size.height - 8.dp.toPx()) - 4.dp.toPx()
                if (idx == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, size.height)
                    fillPath.lineTo(x, y)
                } else {
                    val prevNorm = ((series[idx - 1] - rawMin) / range).coerceIn(0f, 1f)
                    val prevY = size.height - prevNorm * (size.height - 8.dp.toPx()) - 4.dp.toPx()
                    val prevX = (idx - 1) * stepX
                    val cx = (prevX + x) / 2f
                    linePath.cubicTo(cx, prevY, cx, y, x, y)
                    fillPath.cubicTo(cx, prevY, cx, y, x, y)
                }
            }
            fillPath.lineTo((series.size - 1) * stepX, size.height)
            fillPath.close()

            if (fillArea) {
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(color.copy(alpha = 0.28f), color.copy(alpha = 0.0f)),
                    ),
                )
            }
            drawPath(
                path = linePath,
                color = color,
                style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round),
            )
            val lastNorm = ((series.last() - rawMin) / range).coerceIn(0f, 1f)
            val lastY = size.height - lastNorm * (size.height - 8.dp.toPx()) - 4.dp.toPx()
            drawCircle(
                color = color,
                radius = 4.dp.toPx(),
                center = Offset((series.size - 1) * stepX, lastY),
            )
        }

        drawSeries(values, lineColor, fillArea = true)
        if (secondaryValues != null) {
            drawSeries(secondaryValues, secondaryColor, fillArea = false)
        }
    }
}

@Composable
fun WifiSignalArcMeter(
    rssiDbm: Int?,
    signalPercent: Int,
    quality: SignalQuality,
    modifier: Modifier = Modifier,
) {
    val pulseColors = LocalPulseColors.current
    val signalColor = when (quality) {
        SignalQuality.EXCELLENT -> pulseColors.excellent
        SignalQuality.GOOD -> pulseColors.good
        SignalQuality.FAIR -> pulseColors.fair
        SignalQuality.WEAK -> pulseColors.weak
        SignalQuality.NONE -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val animatedPct by animateFloatAsState(
        targetValue = (signalPercent / 100f).coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "wifi_arc",
    )

    val trackColor = pulseColors.gaugeTrack

    Box(
        modifier = modifier
            .size(width = 220.dp, height = 136.dp)
            .semantics {
                contentDescription = if (rssiDbm != null) {
                    "Wi-Fi signal strength $rssiDbm dBm, ${quality.label}"
                } else {
                    "Wi-Fi signal strength unavailable"
                }
            },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 14.dp.toPx()
            val diameter = size.width - stroke - 16.dp.toPx()
            val topLeft = Offset((size.width - diameter) / 2f, stroke / 2f + 10.dp.toPx())
            val arcSize = Size(diameter, diameter)

            drawArc(
                color = trackColor,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )

            if (animatedPct > 0.01f) {
                drawArc(
                    brush = Brush.horizontalGradient(
                        colors = listOf(pulseColors.weak, pulseColors.fair, signalColor),
                    ),
                    startAngle = 180f,
                    sweepAngle = 180f * animatedPct,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(bottom = 6.dp),
        ) {
            Text(
                text = if (rssiDbm != null) "$rssiDbm" else "—",
                style = MaterialTheme.typography.displayLarge.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 40.sp,
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "dBm",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = signalColor.copy(alpha = 0.16f),
                ) {
                    Text(
                        text = "${quality.label} • $signalPercent%",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = signalColor,
                    )
                }
            }
        }
    }
}

@Composable
fun ChannelSpectrumChart(
    networks: List<NearbyWifiNetwork>,
    band: WifiBandFilter,
    modifier: Modifier = Modifier,
) {
    val pulseColors = LocalPulseColors.current
    val bandNetworks = networks.filter { it.band == band }
    val palette = listOf(
        pulseColors.download,
        pulseColors.upload,
        pulseColors.ping,
        pulseColors.indigo,
        pulseColors.weak,
    )
    val gridColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant

    val xTicks: List<Int>
    val minX: Float
    val maxX: Float
    when (band) {
        WifiBandFilter.BAND_2_4 -> {
            minX = -1f
            maxX = 16f
            xTicks = listOf(1, 3, 6, 9, 11, 14)
        }
        WifiBandFilter.BAND_5 -> {
            minX = 30f
            maxX = 170f
            xTicks = listOf(36, 48, 64, 100, 132, 149, 165)
        }
        WifiBandFilter.BAND_6 -> {
            minX = 1f
            maxX = 235f
            xTicks = listOf(5, 37, 69, 101, 133, 165, 197, 229)
        }
    }

    Canvas(modifier = modifier) {
        val bottomPad = 24.dp.toPx()
        val topPad = 18.dp.toPx()
        val chartH = size.height - bottomPad - topPad
        val minDbm = -100f
        val maxDbm = -30f

        val textPaint = android.graphics.Paint().apply {
            color = labelColor.toArgb()
            textSize = 10.sp.toPx()
            textAlign = android.graphics.Paint.Align.CENTER
            isAntiAlias = true
        }
        val peakPaint = android.graphics.Paint().apply {
            textSize = 9.5.sp.toPx()
            textAlign = android.graphics.Paint.Align.CENTER
            isAntiAlias = true
            isFakeBoldText = true
        }

        // Horizontal dBm grid lines
        listOf(-40, -60, -80, -100).forEach { dbm ->
            val norm = (dbm - minDbm) / (maxDbm - minDbm)
            val y = topPad + chartH * (1f - norm)
            drawLine(
                color = gridColor,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 6f)),
            )
        }

        // Channel tick labels on bottom axis
        xTicks.forEach { ch ->
            val x = ((ch - minX) / (maxX - minX)) * size.width
            drawContext.canvas.nativeCanvas.drawText(
                ch.toString(),
                x,
                size.height - 6.dp.toPx(),
                textPaint,
            )
        }

        // Draw parabolic channel curves for each AP
        bandNetworks.take(12).forEachIndexed { idx, ap ->
            val color = if (ap.isConnectedAp) pulseColors.excellent else palette[idx % palette.size]
            val halfWidthCh = when (band) {
                WifiBandFilter.BAND_2_4 -> (ap.channelWidthMhz / 10f).coerceIn(2.2f, 4.4f)
                WifiBandFilter.BAND_5 -> (ap.channelWidthMhz / 10f).coerceIn(2.5f, 16f)
                WifiBandFilter.BAND_6 -> (ap.channelWidthMhz / 10f).coerceIn(3f, 24f)
            }
            val startCh = ap.channel - halfWidthCh
            val endCh = ap.channel + halfWidthCh
            val peakNorm = ((ap.rssiDbm - minDbm) / (maxDbm - minDbm)).coerceIn(0.08f, 1f)
            val baseY = topPad + chartH
            val peakY = baseY - peakNorm * chartH
            val xLeft = ((startCh - minX) / (maxX - minX)) * size.width
            val xCenter = ((ap.channel - minX) / (maxX - minX)) * size.width
            val xRight = ((endCh - minX) / (maxX - minX)) * size.width

            val curvePath = Path().apply {
                moveTo(xLeft, baseY)
                quadraticTo(xCenter, peakY - (baseY - peakY) * 0.85f, xRight, baseY)
            }
            drawPath(
                path = curvePath,
                color = color.copy(alpha = if (ap.isConnectedAp) 0.28f else 0.14f),
            )
            drawPath(
                path = curvePath,
                color = color,
                style = Stroke(width = if (ap.isConnectedAp) 2.6.dp.toPx() else 1.8.dp.toPx()),
            )
            peakPaint.color = color.toArgb()
            val shortName = if (ap.ssid.length > 12) ap.ssid.take(11) + "…" else ap.ssid
            drawContext.canvas.nativeCanvas.drawText(
                shortName,
                xCenter.coerceIn(32.dp.toPx(), size.width - 32.dp.toPx()),
                (peakY - 4.dp.toPx()).coerceAtLeast(10.dp.toPx()),
                peakPaint,
            )
        }
    }
}

@Composable
fun MetricPill(
    label: String,
    value: String,
    unit: String,
    accent: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, LocalPulseColors.current.cardBorder.copy(alpha = 0.55f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = accent,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 0.8.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                Text(
                    text = unit,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 1.dp),
                )
            }
        }
    }
}

@Composable
fun SignalBarsIndicator(
    rssiDbm: Int,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val activeBars = when {
        rssiDbm >= -50 -> 4
        rssiDbm >= -62 -> 3
        rssiDbm >= -74 -> 2
        else -> 1
    }
    val inactiveColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f)
    Canvas(modifier = modifier.size(width = 22.dp, height = 18.dp)) {
        val barWidth = size.width / 5.5f
        val gap = (size.width - barWidth * 4) / 3f
        for (i in 0 until 4) {
            val hFrac = 0.3f + i * 0.23f
            val h = size.height * hFrac
            val x = i * (barWidth + gap)
            drawRoundRect(
                color = if (i < activeBars) color else inactiveColor,
                topLeft = Offset(x, size.height - h),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
            )
        }
    }
}
