package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.GlassFillBottom
import com.example.ui.theme.GlassFillMid
import com.example.ui.theme.GlassFillStrong
import com.example.ui.theme.GlassFillTop
import com.example.ui.theme.GlassStrokeBright
import com.example.ui.theme.GlassStrokeCyan
import com.example.ui.theme.GlassStrokeSubtle
import com.example.ui.theme.GlassStrokeViolet
import com.example.ui.theme.HoloCyan
import com.example.ui.theme.HoloIce
import com.example.ui.theme.HoloSapphire
import com.example.ui.theme.HoloViolet
import com.example.ui.theme.ObsidianVoid
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class AmbientSpeck(
    val xSeed: Float,
    val ySeed: Float,
    val radius: Float,
    val depth: Float,
    val isCyan: Boolean
)

private val AMBIENT_SPECKS = List(28) { i ->
    AmbientSpeck(
        xSeed = ((i * 0.6180339f) % 1f),
        ySeed = ((i * 0.381966f + 0.13f) % 1f),
        radius = 1.6f + (i % 4) * 1.1f,
        depth = 0.35f + (i % 5) * 0.18f,
        isCyan = i % 2 == 0
    )
}

@Composable
fun ObsidianAuroraBackground(
    tilt: MotionTilt,
    lightingIntensity: Float = 0.9f,
    touchPoint: Offset? = null,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "aurora_ultra")
    val drift by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "aurora_phase"
    )
    val shimmer by infiniteTransition.animateFloat(
        initialValue = -0.4f,
        targetValue = 1.4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aurora_shimmer"
    )
    val clamped = lightingIntensity.coerceIn(0.25f, 1f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_obsidian_aurora_bg_1797669833016),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = 1.15f
                    scaleY = 1.15f
                    translationX = tilt.x * 32f + cos(drift) * 16f
                    translationY = tilt.y * 32f + sin(drift) * 20f
                    alpha = 0.92f
                }
        )

        // Multi-depth liquid caustics, silky light curtains, and floating parallax dust
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            val cyanCenter = Offset(
                x = w * (0.20f + tilt.x * 0.19f + cos(drift) * 0.08f),
                y = h * (0.18f + tilt.y * 0.16f + sin(drift * 0.8f) * 0.06f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        HoloCyan.copy(alpha = 0.24f * clamped),
                        HoloSapphire.copy(alpha = 0.09f * clamped),
                        Color.Transparent
                    ),
                    center = cyanCenter,
                    radius = size.minDimension * 0.80f
                ),
                radius = size.minDimension * 0.80f,
                center = cyanCenter
            )

            val violetCenter = Offset(
                x = w * (0.84f - tilt.x * 0.18f + sin(drift * 0.7f) * 0.07f),
                y = h * (0.78f - tilt.y * 0.15f + cos(drift) * 0.07f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        HoloViolet.copy(alpha = 0.23f * clamped),
                        HoloSapphire.copy(alpha = 0.08f * clamped),
                        Color.Transparent
                    ),
                    center = violetCenter,
                    radius = size.minDimension * 0.82f
                ),
                radius = size.minDimension * 0.82f,
                center = violetCenter
            )

            // Diagonal silky prism veil sweeping gently across the backdrop
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        HoloCyan.copy(alpha = 0.045f * clamped),
                        HoloViolet.copy(alpha = 0.055f * clamped),
                        Color.Transparent
                    ),
                    start = Offset(w * (shimmer - 0.3f) + tilt.x * 120f, 0f),
                    end = Offset(w * (shimmer + 0.35f) - tilt.x * 90f, h)
                )
            )

            // Depth-layered bokeh ambient specks reacting to tilt
            for (speck in AMBIENT_SPECKS) {
                val px = (speck.xSeed * w + tilt.x * 46f * speck.depth + cos(drift + speck.xSeed * 6f) * 14f)
                    .mod(w)
                val py = (speck.ySeed * h + tilt.y * 46f * speck.depth + sin(drift + speck.ySeed * 6f) * 16f)
                    .mod(h)
                val alpha = (0.14f + 0.22f * speck.depth) * clamped *
                    (0.7f + 0.3f * sin(drift * 2f + speck.xSeed * 10f))
                drawCircle(
                    color = (if (speck.isCyan) HoloIce else HoloViolet).copy(alpha = alpha),
                    radius = speck.radius,
                    center = Offset(px, py)
                )
            }

            if (touchPoint != null) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            HoloCyan.copy(alpha = 0.20f * clamped),
                            Color.Transparent
                        ),
                        center = touchPoint,
                        radius = size.minDimension * 0.45f
                    ),
                    radius = size.minDimension * 0.45f,
                    center = touchPoint
                )
            }
        }

        content()
    }
}

@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(26.dp),
    tilt: MotionTilt = MotionTilt(),
    lightingIntensity: Float = 0.9f,
    accentColor: Color = HoloCyan,
    elevated: Boolean = false,
    borderWidth: Dp = 1.15.dp,
    contentPadding: Dp = 16.dp,
    interactiveRipple: Boolean = true,
    enableTiltPerspective: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val scope = rememberCoroutineScope()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (onClick != null && isPressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 460f),
        label = "glass_scale"
    )
    var lastTouch by remember { mutableStateOf<Offset?>(null) }
    val rippleProgress = remember { Animatable(1f) }
    val clamped = lightingIntensity.coerceIn(0.25f, 1f)

    val sheenTransition = rememberInfiniteTransition(label = "glass_sheen")
    val sheenPhase by sheenTransition.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (elevated) 5600 else 8400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sheen_pos"
    )

    val touchModifier = if (interactiveRipple) {
        Modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                lastTouch = down.position
                scope.launch {
                    rippleProgress.snapTo(0f)
                    rippleProgress.animateTo(1f, tween(680))
                }
                waitForUpOrCancellation()
            }
        }
    } else {
        Modifier
    }

    val clickModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = ripple(bounded = true, color = accentColor.copy(alpha = 0.35f)),
            onClick = onClick
        )
    } else {
        Modifier
    }

    val fillBrush = remember(tilt.x, tilt.y, elevated, clamped, accentColor) {
        val topAlpha = (if (elevated) 0.28f else 0.18f) * (0.65f + 0.35f * clamped)
        Brush.linearGradient(
            colors = listOf(
                GlassFillTop.copy(alpha = topAlpha),
                GlassFillMid.copy(alpha = 0.12f + 0.06f * clamped),
                GlassFillBottom.copy(alpha = if (elevated) 0.48f else 0.34f)
            ),
            start = Offset(x = -240f * tilt.x, y = -180f * tilt.y),
            end = Offset(x = 920f - 240f * tilt.x, y = 720f - 180f * tilt.y)
        )
    }

    val rimBrush = remember(tilt.x, tilt.y, accentColor, clamped, elevated) {
        Brush.linearGradient(
            colors = listOf(
                GlassStrokeBright.copy(alpha = (if (elevated) 0.72f else 0.54f) * clamped),
                accentColor.copy(alpha = 0.46f * clamped),
                GlassStrokeSubtle.copy(alpha = 0.24f),
                GlassStrokeViolet.copy(alpha = 0.38f * clamped)
            ),
            start = Offset(x = 420f * tilt.x, y = 0f),
            end = Offset(x = 640f - 320f * tilt.x, y = 520f - 260f * tilt.y)
        )
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                if (enableTiltPerspective) {
                    cameraDistance = 16f * density
                    rotationY = tilt.x * 4.2f
                    rotationX = -tilt.y * 4.2f
                }
            }
            .clip(shape)
            .background(fillBrush)
            .border(width = borderWidth, brush = rimBrush, shape = shape)
            .drawWithContent {
                drawContent()

                // Optical crystal top bezel specular line
                drawLine(
                    brush = Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = (if (elevated) 0.36f else 0.20f) * clamped),
                            accentColor.copy(alpha = 0.22f * clamped),
                            Color.Transparent
                        )
                    ),
                    start = Offset(size.width * 0.12f, 1.5f),
                    end = Offset(size.width * 0.88f, 1.5f),
                    strokeWidth = 1.6f,
                    cap = StrokeCap.Round
                )

                // Moving liquid specular glint responding to device tilt
                val glintX = size.width * (0.5f + tilt.x * 0.46f)
                val glintY = size.height * (0.08f + tilt.y * 0.20f)
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.16f * clamped),
                            accentColor.copy(alpha = 0.07f * clamped),
                            Color.Transparent
                        ),
                        center = Offset(glintX, glintY),
                        radius = size.maxDimension * 0.68f
                    )
                )

                // Subtle moving prismatic sheen ribbon for elevated glass surfaces
                if (elevated) {
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.055f * clamped),
                                Color.Transparent
                            ),
                            start = Offset(size.width * (sheenPhase - 0.18f), 0f),
                            end = Offset(size.width * (sheenPhase + 0.18f), size.height)
                        )
                    )
                }

                // Dual concentric caustic fluid rings beneath fingertip touch
                val tp = lastTouch
                val p = rippleProgress.value
                if (tp != null && p < 0.99f) {
                    val alpha = (1f - p) * 0.44f * clamped
                    val radius = 20f + p * size.maxDimension * 0.80f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                accentColor.copy(alpha = alpha * 0.46f),
                                Color.White.copy(alpha = alpha * 0.28f),
                                Color.Transparent
                            ),
                            center = tp,
                            radius = radius
                        ),
                        radius = radius,
                        center = tp
                    )
                    drawCircle(
                        color = HoloIce.copy(alpha = alpha * 0.65f),
                        radius = radius * 0.72f,
                        center = tp,
                        style = Stroke(width = (2.6f * (1f - p)).coerceAtLeast(0.6f))
                    )
                }
            }
            .then(touchModifier)
            .then(clickModifier)
            .padding(contentPadding),
        content = content
    )
}

@Composable
fun LiquidGlassPillButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tilt: MotionTilt = MotionTilt(),
    lightingIntensity: Float = 0.9f,
    accentColor: Color = HoloCyan,
    secondaryColor: Color = HoloViolet,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(28.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.955f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 480f),
        label = "pill_scale"
    )
    val clamped = lightingIntensity.coerceIn(0.25f, 1f)

    val bgBrush = Brush.linearGradient(
        colors = if (enabled) {
            listOf(
                accentColor.copy(alpha = 0.96f),
                HoloSapphire.copy(alpha = 0.93f),
                secondaryColor.copy(alpha = 0.90f)
            )
        } else {
            listOf(
                GlassFillStrong.copy(alpha = 0.25f),
                GlassFillBottom.copy(alpha = 0.35f)
            )
        },
        start = Offset(x = -120f * tilt.x, y = 0f),
        end = Offset(x = 760f - 120f * tilt.x, y = 140f - 80f * tilt.y)
    )

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 52.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .drawBehind {
                if (enabled) {
                    drawRoundRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                accentColor.copy(alpha = 0.42f * clamped),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.5f, size.height * 0.5f),
                            radius = size.width * 0.66f
                        )
                    )
                }
            }
            .clip(shape)
            .background(bgBrush)
            .border(
                width = 1.2.dp,
                brush = Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = if (enabled) 0.85f else 0.2f),
                        GlassStrokeCyan.copy(alpha = if (enabled) 0.6f else 0.1f)
                    )
                ),
                shape = shape
            )
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = Color.White.copy(alpha = 0.38f)),
                onClick = onClick
            )
            .padding(horizontal = 24.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
        content = content
    )
}
