package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.HoloCyan
import com.example.ui.theme.HoloIce
import com.example.ui.theme.HoloMint
import com.example.ui.theme.HoloSapphire
import com.example.ui.theme.HoloViolet
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class ReactorState(val statusLabel: String) {
    STANDBY("ONLINE · TAP TO SPEAK"),
    THINKING("PROCESSING NEURAL QUERY"),
    SPEAKING("TRANSMITTING AUDIO"),
    ERROR("SYSTEM ALERT")
}

@Composable
fun ArcReactorCore(
    state: ReactorState,
    tilt: MotionTilt,
    lightingIntensity: Float = 0.92f,
    hapticsEnabled: Boolean = true,
    size: Dp = 256.dp,
    onTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    var angle by remember { mutableFloatStateOf(0f) }
    var pulseTime by remember { mutableFloatStateOf(0f) }
    var lastFrame by remember { mutableLongStateOf(0L) }

    val speed = when (state) {
        ReactorState.STANDBY -> 1.0f
        ReactorState.THINKING -> 3.4f
        ReactorState.SPEAKING -> 2.3f
        ReactorState.ERROR -> 0.5f
    }

    val coreColor = when (state) {
        ReactorState.STANDBY -> HoloCyan
        ReactorState.THINKING -> HoloViolet
        ReactorState.SPEAKING -> HoloMint
        ReactorState.ERROR -> ErrorCrimson
    }

    val targetScale = when (state) {
        ReactorState.STANDBY -> 1f
        ReactorState.THINKING -> 1.06f
        ReactorState.SPEAKING -> 1.045f
        ReactorState.ERROR -> 0.98f
    }

    val animatedScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 140f),
        label = "arc_scale"
    )

    LaunchedEffect(speed) {
        lastFrame = 0L
        while (true) {
            withFrameNanos { nanos ->
                if (lastFrame == 0L) {
                    lastFrame = nanos
                } else {
                    val dt = ((nanos - lastFrame) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                    lastFrame = nanos
                    angle += dt * 36f * speed
                    pulseTime += dt * speed
                }
            }
        }
    }

    val clampedLight = lightingIntensity.coerceIn(0.25f, 1f)
    val cdText = stringResource(id = R.string.cd_arc_reactor)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .semantics { contentDescription = cdText }
            .graphicsLayer {
                scaleX = animatedScale
                scaleY = animatedScale
                translationX = tilt.x * 14f
                translationY = tilt.y * 14f
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                if (hapticsEnabled) {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                }
                onTap()
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(this.size.width * 0.5f, this.size.height * 0.5f)
            val maxR = this.size.minDimension * 0.46f
            val breath = 1f + sin(pulseTime * 3.1f) * (if (state == ReactorState.SPEAKING) 0.05f else 0.02f)

            // Outer ambient Stark bloom
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        coreColor.copy(alpha = 0.34f * clampedLight),
                        HoloSapphire.copy(alpha = 0.16f * clampedLight),
                        Color.Transparent
                    ),
                    center = c,
                    radius = maxR * 1.18f * breath
                ),
                radius = maxR * 1.18f * breath,
                center = c
            )

            // Outer precision compass ticks (60 ticks)
            val tickCount = 60
            rotate(degrees = angle * 0.25f, pivot = c) {
                for (i in 0 until tickCount) {
                    val rad = (i * 6.0) * PI / 180.0
                    val isMajor = i % 5 == 0
                    val innerR = maxR * (if (isMajor) 0.86f else 0.90f)
                    val outerR = maxR * 0.96f
                    val start = Offset(
                        c.x + (cos(rad) * innerR).toFloat(),
                        c.y + (sin(rad) * innerR).toFloat()
                    )
                    val end = Offset(
                        c.x + (cos(rad) * outerR).toFloat(),
                        c.y + (sin(rad) * outerR).toFloat()
                    )
                    drawLine(
                        color = (if (isMajor) HoloIce else coreColor).copy(
                            alpha = (if (isMajor) 0.65f else 0.26f) * clampedLight
                        ),
                        start = start,
                        end = end,
                        strokeWidth = if (isMajor) 2.2f else 1.2f,
                        cap = StrokeCap.Round
                    )
                }
            }

            // Counter-rotating outer segmented arc reticle
            val segR = maxR * 0.81f
            val segBox = Size(segR * 2f, segR * 2f)
            val segTopLeft = Offset(c.x - segR, c.y - segR)
            rotate(degrees = -angle * 0.85f, pivot = c) {
                for (k in 0 until 4) {
                    drawArc(
                        color = coreColor.copy(alpha = 0.72f * clampedLight),
                        startAngle = k * 90f + 12f,
                        sweepAngle = 54f,
                        useCenter = false,
                        topLeft = segTopLeft,
                        size = segBox,
                        style = Stroke(width = 4.2f, cap = StrokeCap.Round)
                    )
                }
            }

            // Mid palladium coil ring with 10 glowing energy blocks
            val coilR = maxR * 0.64f
            drawCircle(
                color = Color(0x28050D22),
                radius = coilR + 10f,
                center = c
            )
            drawCircle(
                color = coreColor.copy(alpha = 0.35f * clampedLight),
                radius = coilR,
                center = c,
                style = Stroke(width = 2.0f)
            )
            rotate(degrees = angle * 1.15f, pivot = c) {
                val coilBox = Size(coilR * 2f, coilR * 2f)
                val coilTopLeft = Offset(c.x - coilR, c.y - coilR)
                for (k in 0 until 10) {
                    val activeGlow = if (state == ReactorState.SPEAKING) {
                        0.45f + 0.55f * ((sin(pulseTime * 8f + k * 0.9f) + 1f) * 0.5f)
                    } else {
                        0.72f
                    }
                    drawArc(
                        color = HoloIce.copy(alpha = activeGlow * clampedLight),
                        startAngle = k * 36f + 6f,
                        sweepAngle = 22f,
                        useCenter = false,
                        topLeft = coilTopLeft,
                        size = coilBox,
                        style = Stroke(width = 11f, cap = StrokeCap.Butt)
                    )
                }
            }

            // Inner high-speed radar sweep ring
            val radarR = maxR * 0.49f
            rotate(degrees = angle * 2.1f, pivot = c) {
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(Color.Transparent, coreColor.copy(alpha = 0.9f * clampedLight), HoloIce),
                        center = c
                    ),
                    startAngle = 0f,
                    sweepAngle = 210f,
                    useCenter = false,
                    topLeft = Offset(c.x - radarR, c.y - radarR),
                    size = Size(radarR * 2f, radarR * 2f),
                    style = Stroke(width = 3.2f, cap = StrokeCap.Round)
                )
            }

            // Live expanding voice pulse rings when speaking or thinking
            if (state == ReactorState.SPEAKING || state == ReactorState.THINKING) {
                for (ring in 0 until 2) {
                    val p = ((pulseTime * 0.85f + ring * 0.5f) % 1f)
                    drawCircle(
                        color = coreColor.copy(alpha = (1f - p) * 0.58f * clampedLight),
                        radius = maxR * (0.40f + p * 0.72f),
                        center = c,
                        style = Stroke(width = (3.5f * (1f - p)).coerceAtLeast(1f))
                    )
                }
            }

            // Glowing central plasma aperture
            val coreR = maxR * 0.37f * breath
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.92f),
                        HoloIce.copy(alpha = 0.80f),
                        coreColor.copy(alpha = 0.65f),
                        Color(0xFF06112B).copy(alpha = 0.90f)
                    ),
                    center = Offset(c.x + tilt.x * 10f, c.y + tilt.y * 10f),
                    radius = coreR * 1.1f
                ),
                radius = coreR,
                center = c
            )
            drawCircle(
                color = HoloIce.copy(alpha = 0.92f),
                radius = coreR,
                center = c,
                style = Stroke(width = 2.6f)
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = when (state) {
                    ReactorState.THINKING -> Icons.Rounded.GraphicEq
                    ReactorState.SPEAKING -> Icons.Rounded.Stop
                    else -> Icons.Rounded.Mic
                },
                contentDescription = null,
                tint = Color(0xFF041021),
                modifier = Modifier.size(30.dp)
            )
            Text(
                text = when (state) {
                    ReactorState.STANDBY -> "SPEAK"
                    ReactorState.THINKING -> "SYNC"
                    ReactorState.SPEAKING -> "STOP"
                    ReactorState.ERROR -> "RETRY"
                },
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = Color(0xFF041021)
            )
        }
    }
}
