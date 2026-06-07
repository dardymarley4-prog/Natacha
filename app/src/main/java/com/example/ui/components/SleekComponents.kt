package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import kotlin.math.cos
import kotlin.math.sin

/**
 * Custom glassmorphism card styled with neon edges and dark transparent backdrops
 */
@Composable
fun CyberCard(
    modifier: Modifier = Modifier,
    glowColor: Color = NeonCyan,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF0C0E14).copy(alpha = 0.85f))
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        glowColor.copy(alpha = 0.4f),
                        Color.White.copy(alpha = 0.05f)
                    )
                ),
                shape = RoundedCornerShape(12.dp)
            )
            .padding(14.dp)
    ) {
        Column {
            content()
        }
    }
}

/**
 * Dynamic Audio Knob - Potentiomètre rotatif tactile professionnel en Compose
 * Drag vertically UP to increase, DOWN to decrease.
 */
@Composable
fun AudioKnob(
    value: Float,
    onValueChange: (Float) -> Unit,
    range: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    label: String,
    valueDisplay: String,
    glowColor: Color = NeonCyan
) {
    Column(
        modifier = modifier.testTag("knob_${label.lowercase().replace(" ", "_")}"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                color = MutedText,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
        )
        
        Spacer(modifier = Modifier.height(6.dp))

        Box(
            modifier = Modifier
                .size(72.dp)
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        // Moving finger up (negative delta Y) increases the value
                        val sensitivity = 150f
                        val delta = -dragAmount.y / sensitivity
                        val newValue = (value + delta * (range.endInclusive - range.start)).coerceIn(range)
                        onValueChange(newValue)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            // Background ring and active arc
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2, size.height / 2)
                val radius = size.width / 2 - 8.dp.toPx()
                
                // Draw background circle track
                drawCircle(
                    color = Color(0xFF1E232E),
                    radius = radius,
                    center = center,
                    style = Stroke(width = 4.dp.toPx())
                )

                // Calculate progress angle (270 degrees sweep, symmetric from bottom)
                val fraction = (value - range.start) / (range.endInclusive - range.start)
                val startAngle = 135f
                val sweepAngle = 270f * fraction

                // Active glowing arc path
                drawArc(
                    color = glowColor,
                    startAngle = startAngle,
                    sweepAngle = sweepAngle,
                    useCenter = false,
                    size = size.copy(width = radius * 2, height = radius * 2).let {
                        androidx.compose.ui.geometry.Size(it.width, it.height)
                    },
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round),
                    topLeft = Offset(center.x - radius, center.y - radius)
                )

                // Draw physical indicator tick marker inside the knob
                val angleRad = Math.toRadians((startAngle + sweepAngle).toDouble())
                val tickStartLen = radius - 14.dp.toPx()
                val tickEndLen = radius - 4.dp.toPx()

                val startX = center.x + tickStartLen * cos(angleRad).toFloat()
                val startY = center.y + tickStartLen * sin(angleRad).toFloat()
                val endX = center.x + tickEndLen * cos(angleRad).toFloat()
                val endY = center.y + tickEndLen * sin(angleRad).toFloat()

                drawLine(
                    color = Color.White,
                    start = Offset(startX, startY),
                    end = Offset(endX, endY),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Real physical core circle plate
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color(0xFF232A35), Color(0xFF0F1116))
                        )
                    )
                    .border(1.dp, Color.White.copy(alpha = 0.15f), CircleShape)
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = valueDisplay,
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                color = glowColor,
                fontWeight = FontWeight.Bold
            )
        )
    }
}

/**
 * High-performance LED VU Meter Segment Bar
 * Reads db decibel levels and draws beautiful analog-style LED blocks with a peak decay hold dot on Canvas.
 */
@Composable
fun VUMeter(
    dbLevel: Float, // -60f to 0f
    modifier: Modifier = Modifier
) {
    var peakDb by remember { mutableStateOf(-60f) }
    var peakTicks by remember { mutableStateOf(0) }

    LaunchedEffect(dbLevel) {
        if (dbLevel > peakDb) {
            peakDb = dbLevel
            peakTicks = 0
        } else {
            peakTicks++
            if (peakTicks > 4) {
                peakDb = (peakDb - 1.2f).coerceAtLeast(-60f)
            }
        }
    }

    Canvas(
        modifier = modifier
            .width(14.dp)
            .fillMaxHeight()
            .background(Color(0xFF090A0D), RoundedCornerShape(2.dp))
            .border(0.5.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(2.dp))
            .padding(vertical = 2.dp, horizontal = 1.dp)
    ) {
        val w = size.width
        val h = size.height
        val segments = 14
        val gap = 1.5.dp.toPx()
        val totalSegHeight = h - (gap * (segments - 1))
        val segHeight = totalSegHeight / segments

        val dbMin = -45f
        val dbMax = 0f

        val activeCount = if (dbLevel <= dbMin) {
            0
        } else {
            val ratio = (dbLevel - dbMin) / (dbMax - dbMin)
            (ratio * segments).toInt().coerceIn(0, segments)
        }

        val peakSegment = if (peakDb <= dbMin) {
            0
        } else {
            val ratio = (peakDb - dbMin) / (dbMax - dbMin)
            (ratio * segments).toInt().coerceIn(0, segments)
        }

        for (i in 0 until segments) {
            val isLit = i < activeCount
            val isPeak = i == (peakSegment - 1) && peakSegment > 1

            val segColor = when {
                i >= 11 -> if (isLit) NeonPink else if (isPeak) NeonPink.copy(alpha = 0.8f) else Color(0xFF2C0718)
                i >= 7 -> if (isLit) HotOrange else if (isPeak) HotOrange.copy(alpha = 0.8f) else Color(0xFF2B1503)
                else -> if (isLit) SignalGreen else if (isPeak) SignalGreen.copy(alpha = 0.8f) else Color(0xFF052512)
            }

            val yOffset = h - (i + 1) * (segHeight + gap) + gap
            drawRect(
                color = segColor,
                topLeft = Offset(0f, yOffset),
                size = androidx.compose.ui.geometry.Size(w, segHeight)
            )
        }
    }
}

/**
 * Logarithmic Volume Fader
 * Custom-drawn slide handle with tick marks matching hardware mixing tables.
 */
@Composable
fun LogarithmicFader(
    value: Float, // Current fader position (0.0 to 1.0)
    onValueChange: (Float) -> Unit,
    trackColor: Color,
    modifier: Modifier = Modifier
) {
    var width by remember { mutableStateOf(1f) }

    Box(
        modifier = modifier
            .height(36.dp)
            .onSizeChanged { width = it.width.toFloat() }
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    val delta = dragAmount.x / width
                    val newValue = (value + delta).coerceIn(0f, 1f)
                    onValueChange(newValue)
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val h = size.height
            val w = size.width
            val midY = h / 2f
            
            val grooveHeight = 3.dp.toPx()
            val margin = 10.dp.toPx()
            val trackW = w - margin * 2
            
            // Background Slot
            drawRoundRect(
                color = Color(0xFF0C0E12),
                topLeft = Offset(margin, midY - grooveHeight / 2),
                size = androidx.compose.ui.geometry.Size(trackW, grooveHeight),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
            )
            
            // Decibel/Level Ticks
            val ticksCount = 10
            for (i in 0 until ticksCount) {
                val tickX = margin + (trackW * (i / (ticksCount - 1).toFloat()))
                val isCenter = i == 7 // 0 dB mark
                val tickHeight = if (isCenter) 8.dp.toPx() else 4.dp.toPx()
                
                // Top tick
                drawLine(
                    color = Color.White.copy(alpha = 0.15f),
                    start = Offset(tickX, midY - 6.dp.toPx()),
                    end = Offset(tickX, midY - 6.dp.toPx() - tickHeight),
                    strokeWidth = 1.dp.toPx()
                )
                // Bottom tick
                drawLine(
                    color = Color.White.copy(alpha = 0.15f),
                    start = Offset(tickX, midY + 6.dp.toPx()),
                    end = Offset(tickX, midY + 6.dp.toPx() + tickHeight),
                    strokeWidth = 1.dp.toPx()
                )
            }

            // Fill under active handle
            val handleX = margin + (trackW * value)
            drawRoundRect(
                color = trackColor.copy(alpha = 0.25f),
                topLeft = Offset(margin, midY - 1.dp.toPx()),
                size = androidx.compose.ui.geometry.Size((handleX - margin).coerceAtLeast(0f), 2.dp.toPx()),
                cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
            )

            // Metallic Handle Slider Cap
            val capW = 12.dp.toPx()
            val capH = 22.dp.toPx()

            // Shadow glow
            drawRoundRect(
                color = trackColor.copy(alpha = 0.3f),
                topLeft = Offset(handleX - capW / 2 - 2f, midY - capH / 2 - 2f),
                size = androidx.compose.ui.geometry.Size(capW + 4f, capH + 4f),
                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                style = Stroke(width = 1.5.dp.toPx())
            )

            // Fader Body representation
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF384352), Color(0xFF151A22))
                ),
                topLeft = Offset(handleX - capW / 2, midY - capH / 2),
                size = androidx.compose.ui.geometry.Size(capW, capH),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
            )

            // High-visibility center slice mark
            drawLine(
                color = trackColor,
                start = Offset(handleX, midY - capH / 2 + 2.dp.toPx()),
                end = Offset(handleX, midY + capH / 2 - 2.dp.toPx()),
                strokeWidth = 2.dp.toPx()
            )
        }
    }
}

/**
 * Waveform scope rendering moving signals or record buffers
 */
@Composable
fun WaveformScope(
    buffer: FloatArray,
    isActive: Boolean,
    modifier: Modifier = Modifier,
    waveColor: Color = NeonCyan
) {
    Box(
        modifier = modifier
            .background(Color(0xFF080A0E).copy(alpha = 0.5f), RoundedCornerShape(4.dp))
            .border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(4.dp))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val midY = h / 2f
            
            if (buffer.isEmpty()) return@Canvas

            val step = w / buffer.size.toFloat()
            val points = ArrayList<Offset>()

            // Draw center grid horizontal line
            drawLine(
                color = Color.White.copy(alpha = 0.05f),
                start = Offset(0f, midY),
                end = Offset(w, midY),
                strokeWidth = 1f
            )

            // Draw waveform lines
            for (i in buffer.indices) {
                val valY = (buffer[i] * (h / 2.2f))
                val x = i * step
                
                // Draw vertical line centered
                drawLine(
                    color = if (isActive) waveColor else Color(0xFF4C5564),
                    start = Offset(x, midY - valY.coerceIn(-midY, midY)),
                    end = Offset(x, midY + valY.coerceIn(-midY, midY)),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
    }
}
