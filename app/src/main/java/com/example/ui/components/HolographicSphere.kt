package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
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
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

enum class SphereActivityState {
    IDLE,
    THINKING,
    STREAMING,
    ERROR
}

private data class Vec3(val x: Float, val y: Float, val z: Float)

private data class Shockwave(
    val originNorm: Offset,
    val birthTime: Float,
    val strength: Float
)

private val GOLDEN_NODES: List<Vec3> = buildList {
    val count = 132
    val goldenAngle = PI * (3.0 - sqrt(5.0))
    for (i in 0 until count) {
        val y = 1.0 - (i.toDouble() / (count - 1).toDouble()) * 2.0
        val r = sqrt((1.0 - y * y).coerceAtLeast(0.0))
        val theta = goldenAngle * i
        add(Vec3((cos(theta) * r).toFloat(), y.toFloat(), (sin(theta) * r).toFloat()))
    }
}

private val NEURAL_EDGES: List<Pair<Int, Int>> = buildList {
    // Precompute close geodesic neighbors for crisp 3D neural constellation wireframe
    for (i in GOLDEN_NODES.indices) {
        val a = GOLDEN_NODES[i]
        var links = 0
        for (j in i + 1 until GOLDEN_NODES.size) {
            val b = GOLDEN_NODES[j]
            val dx = a.x - b.x
            val dy = a.y - b.y
            val dz = a.z - b.z
            val dSq = dx * dx + dy * dy + dz * dz
            if (dSq < 0.145f) {
                add(i to j)
                links++
                if (links >= 3) break
            }
        }
    }
}

private val ORBIT_DUST: List<Vec3> = buildList {
    val count = 42
    for (i in 0 until count) {
        val t = i.toFloat() / count.toFloat()
        val phi = acos(1f - 2f * ((i * 0.618034f) % 1f))
        val theta = t * 2f * PI.toFloat() * 6f
        val radius = 1.15f + (i % 6) * 0.08f
        add(
            Vec3(
                sin(phi) * cos(theta) * radius,
                cos(phi) * radius,
                sin(phi) * sin(theta) * radius
            )
        )
    }
}

@Composable
fun HolographicSphere(
    tilt: MotionTilt,
    modifier: Modifier = Modifier,
    size: Dp = 240.dp,
    activityState: SphereActivityState = SphereActivityState.IDLE,
    lightingIntensity: Float = 0.92f,
    hapticsEnabled: Boolean = true,
    onTap: (() -> Unit)? = null,
    onEnergyChanged: ((Float) -> Unit)? = null
) {
    val haptics = LocalHapticFeedback.current
    var time by remember { mutableFloatStateOf(0f) }
    var yaw by remember { mutableFloatStateOf(0.45f) }
    var pitch by remember { mutableFloatStateOf(0.24f) }
    var velYaw by remember { mutableFloatStateOf(0f) }
    var velPitch by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var touchForce by remember { mutableFloatStateOf(0f) }
    var touchNorm by remember { mutableStateOf(Offset(0f, 0f)) }
    val shockwaves = remember { mutableStateListOf<Shockwave>() }
    var frameStart by remember { mutableLongStateOf(0L) }

    val pulseScale by animateFloatAsState(
        targetValue = when {
            isDragging -> 1.07f
            activityState == SphereActivityState.THINKING -> 1.055f
            activityState == SphereActivityState.STREAMING -> 1.045f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.46f, stiffness = 135f),
        label = "sphere_scale"
    )

    val speedFactor = when (activityState) {
        SphereActivityState.IDLE -> 1.05f
        SphereActivityState.THINKING -> 2.55f
        SphereActivityState.STREAMING -> 2.0f
        SphereActivityState.ERROR -> 0.55f
    }

    LaunchedEffect(speedFactor) {
        frameStart = 0L
        while (true) {
            withFrameNanos { nanos ->
                if (frameStart == 0L) {
                    frameStart = nanos
                } else {
                    val dt = ((nanos - frameStart) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                    frameStart = nanos
                    time += dt * speedFactor

                    if (!isDragging) {
                        yaw += (0.30f * speedFactor + velYaw) * dt
                        pitch += (sin(time * 0.65f) * 0.07f + velPitch) * dt
                        velYaw *= 0.935f
                        velPitch *= 0.935f
                        touchForce *= 0.91f
                    }
                    shockwaves.removeAll { (time - it.birthTime) > 1.9f }
                    val energy = (
                        (abs(velYaw) + abs(velPitch)) * 0.14f +
                            touchForce * 0.45f +
                            shockwaves.size * 0.18f +
                            if (activityState == SphereActivityState.THINKING) 0.58f else 0.14f
                        ).coerceIn(0f, 1f)
                    onEnergyChanged?.invoke(energy)
                }
            }
        }
    }

    val cdText = stringResource(id = R.string.cd_holographic_sphere)
    val clampedLight = lightingIntensity.coerceIn(0.25f, 1f)

    Box(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = cdText }
            .graphicsLayer {
                scaleX = pulseScale
                scaleY = pulseScale
                translationX = tilt.x * 16f
                translationY = tilt.y * 16f
            }
            .pointerInput(hapticsEnabled) {
                detectTapGestures(
                    onDoubleTap = { offset ->
                        val norm = Offset(
                            ((offset.x / this.size.width) * 2f - 1f).coerceIn(-1f, 1f),
                            ((offset.y / this.size.height) * 2f - 1f).coerceIn(-1f, 1f)
                        )
                        touchNorm = norm
                        touchForce = 1.2f
                        velYaw += 4.6f
                        velPitch += -2.8f
                        shockwaves.add(Shockwave(norm, time, 1.35f))
                        shockwaves.add(Shockwave(Offset(0f, 0f), time - 0.18f, 1.0f))
                        if (hapticsEnabled) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                        onTap?.invoke()
                    },
                    onTap = { offset ->
                        val norm = Offset(
                            ((offset.x / this.size.width) * 2f - 1f).coerceIn(-1f, 1f),
                            ((offset.y / this.size.height) * 2f - 1f).coerceIn(-1f, 1f)
                        )
                        touchNorm = norm
                        touchForce = 1f
                        velYaw += -norm.y * 2.4f + 1.5f
                        velPitch += norm.x * 2.4f
                        shockwaves.add(Shockwave(norm, time, 1f))
                        if (hapticsEnabled) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onTap?.invoke()
                    }
                )
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { start ->
                        isDragging = true
                        touchForce = 0.9f
                        touchNorm = Offset(
                            ((start.x / this.size.width) * 2f - 1f).coerceIn(-1f, 1f),
                            ((start.y / this.size.height) * 2f - 1f).coerceIn(-1f, 1f)
                        )
                    },
                    onDragEnd = { isDragging = false },
                    onDragCancel = { isDragging = false },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val dx = dragAmount.x / (this.size.width.coerceAtLeast(1))
                        val dy = dragAmount.y / (this.size.height.coerceAtLeast(1))
                        yaw += dx * 4.8f
                        pitch = (pitch + dy * 3.8f).coerceIn(-1.35f, 1.35f)
                        velYaw = (dx * 25f).coerceIn(-9f, 9f)
                        velPitch = (dy * 20f).coerceIn(-7f, 7f)
                        touchNorm = Offset(
                            ((change.position.x / this.size.width) * 2f - 1f).coerceIn(-1f, 1f),
                            ((change.position.y / this.size.height) * 2f - 1f).coerceIn(-1f, 1f)
                        )
                        touchForce = 1f
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(this.size.width * 0.5f, this.size.height * 0.5f)
            val radius = this.size.minDimension * 0.34f
            val breath = 1f + sin(time * 2.0f) * 0.028f
            val r = radius * breath

            val primaryColor = when (activityState) {
                SphereActivityState.ERROR -> ErrorCrimson
                SphereActivityState.STREAMING -> HoloMint
                else -> HoloCyan
            }
            val secondaryColor = when (activityState) {
                SphereActivityState.ERROR -> Color(0xFFFFA3B8)
                SphereActivityState.THINKING -> HoloSapphire
                else -> HoloViolet
            }

            // 1. Multi-layer deep atmospheric bloom
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = 0.40f * clampedLight),
                        secondaryColor.copy(alpha = 0.25f * clampedLight),
                        HoloSapphire.copy(alpha = 0.11f * clampedLight),
                        Color.Transparent
                    ),
                    center = center,
                    radius = r * 1.82f
                ),
                radius = r * 1.82f,
                center = center
            )

            val totalYaw = yaw + tilt.x * 0.78f
            val totalPitch = pitch - tilt.y * 0.62f
            val cosY = cos(totalYaw)
            val sinY = sin(totalYaw)
            val cosP = cos(totalPitch)
            val sinP = sin(totalPitch)

            fun project(v: Vec3): Pair<Offset, Float> {
                val x1 = v.x * cosY + v.z * sinY
                val z1 = -v.x * sinY + v.z * cosY
                val y2 = v.y * cosP - z1 * sinP
                val z2 = v.y * sinP + z1 * cosP
                val perspective = 2.65f / (2.65f - z2 * 0.70f)
                return Offset(center.x + x1 * r * perspective, center.y + y2 * r * perspective) to z2
            }

            // 2. Dual astrolabe holographic gimbal rings (back pass)
            drawOrbitalRing(
                project = ::project,
                tiltX = 0.55f + sin(time * 0.4f) * 0.22f,
                tiltZ = 0.35f + time * 0.28f,
                radiusFactor = 1.26f,
                color = primaryColor.copy(alpha = 0.34f * clampedLight),
                strokeWidth = (r * 0.018f).coerceAtLeast(1.2f)
            )
            drawOrbitalRing(
                project = ::project,
                tiltX = -0.68f + cos(time * 0.35f) * 0.20f,
                tiltZ = -0.45f - time * 0.22f,
                radiusFactor = 1.38f,
                color = secondaryColor.copy(alpha = 0.28f * clampedLight),
                strokeWidth = (r * 0.015f).coerceAtLeast(1.0f)
            )

            // 3. Obsidian crystal core backing for dramatic refractive depth
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        HoloSapphire.copy(alpha = 0.40f * clampedLight),
                        Color(0xFF0A1636).copy(alpha = 0.90f),
                        Color(0xFF030612).copy(alpha = 0.96f)
                    ),
                    center = Offset(
                        center.x + tilt.x * r * 0.26f,
                        center.y - r * 0.22f + tilt.y * r * 0.24f
                    ),
                    radius = r * 1.06f
                ),
                radius = r,
                center = center
            )

            // 4. Seven volumetric iridescent 3D plasma ribbons
            val ribbonCount = 7
            val samples = 68
            val shockBoost = shockwaves.sumOf { sw ->
                val age = time - sw.birthTime
                (sin(age * 11f) * (1f - age / 1.9f).coerceAtLeast(0f) * sw.strength).toDouble()
            }.toFloat()

            for (ri in 0 until ribbonCount) {
                val phase = ri * (PI.toFloat() * 2f / ribbonCount)
                val path = Path()
                var avgDepth = 0f
                for (si in 0..samples) {
                    val u = si.toFloat() / samples.toFloat()
                    val t = u * 2f * PI.toFloat()
                    val harmonic = 0.60f +
                        0.21f * sin(t * 2f + time * 1.7f + phase) +
                        0.09f * cos(t * 3f - time * 1.25f + phase * 1.6f) +
                        0.07f * touchForce * sin(t * 4f + time * 6.4f) +
                        0.08f * shockBoost * sin(t * 3f + phase)
                    val lat = sin(t + phase * 0.65f + time * 0.60f) * (0.80f + tilt.y * 0.16f)
                    val lon = t * 1.5f + phase + time * 0.78f + tilt.x * 0.50f
                    val ringR = sqrt((1f - (lat * 0.78f) * (lat * 0.78f)).coerceAtLeast(0.08f))
                    val (pt, z) = project(
                        Vec3(
                            cos(lon) * ringR * harmonic,
                            lat * 0.78f * harmonic,
                            sin(lon) * ringR * harmonic
                        )
                    )
                    avgDepth += z
                    if (si == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
                }
                val normDepth = ((avgDepth / (samples + 1)) + 1f) * 0.5f
                val ribbonColor = when (ri % 3) {
                    0 -> primaryColor
                    1 -> secondaryColor
                    else -> HoloIce
                }
                drawPath(
                    path = path,
                    color = ribbonColor.copy(alpha = (0.14f + normDepth * 0.26f) * clampedLight),
                    style = Stroke(width = r * 0.18f, cap = StrokeCap.Round)
                )
                drawPath(
                    path = path,
                    color = ribbonColor.copy(alpha = (0.48f + normDepth * 0.46f) * clampedLight),
                    style = Stroke(width = r * 0.045f, cap = StrokeCap.Round)
                )
                drawPath(
                    path = path,
                    color = Color.White.copy(alpha = (0.20f + normDepth * 0.28f) * clampedLight),
                    style = Stroke(width = r * 0.014f, cap = StrokeCap.Round)
                )
            }

            // 5. Projected geodesic neural lattice nodes & constellation links
            val projectedNodes = Array(GOLDEN_NODES.size) { idx ->
                val node = GOLDEN_NODES[idx]
                val wave = 1f +
                    sin(time * 2.3f + node.x * 3.4f + node.y * 2.5f) * 0.032f +
                    touchForce * 0.055f * cos((node.x - touchNorm.x) * 4.2f + (node.y - touchNorm.y) * 4.2f)
                project(Vec3(node.x * wave, node.y * wave, node.z * wave))
            }

            for ((aIdx, bIdx) in NEURAL_EDGES) {
                val (ptA, zA) = projectedNodes[aIdx]
                val (ptB, zB) = projectedNodes[bIdx]
                val depth = ((zA + zB) * 0.5f + 1f) * 0.5f
                if (depth > 0.46f) {
                    drawLine(
                        color = primaryColor.copy(alpha = (depth - 0.46f) * 0.42f * clampedLight),
                        start = ptA,
                        end = ptB,
                        strokeWidth = 1.0f
                    )
                }
            }

            for (idx in projectedNodes.indices) {
                val (pt, z) = projectedNodes[idx]
                val depthAlpha = ((z + 1f) * 0.5f).coerceIn(0f, 1f)
                val dotRadius = (1.1f + depthAlpha * 2.4f) * (r / 110f).coerceIn(0.65f, 1.38f)
                val dotColor = if (GOLDEN_NODES[idx].y > 0f) primaryColor else secondaryColor
                drawCircle(
                    color = dotColor.copy(alpha = (0.14f + depthAlpha * 0.72f) * clampedLight),
                    radius = dotRadius,
                    center = pt
                )
            }

            // 6. Outer prismatic crystal dome rim + Fresnel glints
            drawCircle(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        HoloIce.copy(alpha = 0.88f * clampedLight),
                        primaryColor.copy(alpha = 0.72f * clampedLight),
                        HoloSapphire.copy(alpha = 0.36f * clampedLight),
                        secondaryColor.copy(alpha = 0.78f * clampedLight),
                        HoloIce.copy(alpha = 0.88f * clampedLight)
                    ),
                    center = center
                ),
                radius = r,
                center = center,
                style = Stroke(width = (r * 0.032f).coerceAtLeast(2.0f))
            )

            val lightOffset = Offset(
                center.x - r * 0.30f + tilt.x * r * 0.30f + touchNorm.x * touchForce * r * 0.16f,
                center.y - r * 0.34f + tilt.y * r * 0.26f + touchNorm.y * touchForce * r * 0.16f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.65f * clampedLight),
                        HoloIce.copy(alpha = 0.22f * clampedLight),
                        Color.Transparent
                    ),
                    center = lightOffset,
                    radius = r * 0.56f
                ),
                radius = r * 0.98f,
                center = center
            )

            val bounceOffset = Offset(
                center.x + r * 0.28f - tilt.x * r * 0.22f,
                center.y + r * 0.36f - tilt.y * r * 0.18f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        secondaryColor.copy(alpha = 0.38f * clampedLight),
                        Color.Transparent
                    ),
                    center = bounceOffset,
                    radius = r * 0.54f
                ),
                radius = r * 0.98f,
                center = center
            )

            // 7. Orbital stardust
            for ((index, dust) in ORBIT_DUST.withIndex()) {
                val (pt, z) = project(dust)
                val depthAlpha = ((z + 1.3f) / 2.6f).coerceIn(0f, 1f)
                val dustSize = (0.9f + depthAlpha * 2.1f) * (r / 120f).coerceIn(0.6f, 1.35f)
                drawCircle(
                    color = (if (index % 2 == 0) HoloIce else primaryColor)
                        .copy(alpha = (0.16f + depthAlpha * 0.56f) * clampedLight),
                    radius = dustSize,
                    center = pt
                )
            }

            // 8. Expanding shockwave rings from taps & double-tap bursts
            for (sw in shockwaves) {
                val progress = ((time - sw.birthTime) / 1.9f).coerceIn(0f, 1f)
                val alpha = (1f - progress) * 0.78f * clampedLight
                val swCenter = Offset(
                    center.x + sw.originNorm.x * r * 0.32f * (1f - progress),
                    center.y + sw.originNorm.y * r * 0.32f * (1f - progress)
                )
                drawCircle(
                    color = primaryColor.copy(alpha = alpha),
                    radius = r * (0.26f + progress * 1.38f),
                    center = swCenter,
                    style = Stroke(width = (4.0f * (1f - progress)).coerceAtLeast(0.8f))
                )
                drawCircle(
                    color = secondaryColor.copy(alpha = alpha * 0.6f),
                    radius = r * (0.18f + progress * 1.15f),
                    center = swCenter,
                    style = Stroke(width = (2.2f * (1f - progress)).coerceAtLeast(0.5f))
                )
            }

            drawPinpointGlint(lightOffset, r * 0.085f, clampedLight)
        }
    }
}

private fun DrawScope.drawOrbitalRing(
    project: (Vec3) -> Pair<Offset, Float>,
    tiltX: Float,
    tiltZ: Float,
    radiusFactor: Float,
    color: Color,
    strokeWidth: Float
) {
    val path = Path()
    val segs = 56
    val cx = cos(tiltX)
    val sx = sin(tiltX)
    val cz = cos(tiltZ)
    val sz = sin(tiltZ)
    for (i in 0..segs) {
        val a = (i.toFloat() / segs.toFloat()) * 2f * PI.toFloat()
        val bx = cos(a) * radiusFactor
        val bz = sin(a) * radiusFactor
        val y1 = -bz * sx
        val z1 = bz * cx
        val x2 = bx * cz - y1 * sz
        val y2 = bx * sz + y1 * cz
        val (pt, _) = project(Vec3(x2, y2, z1))
        if (i == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
    }
    drawPath(path = path, color = color, style = Stroke(width = strokeWidth))

    // Bright traveling node bead along the ring
    val beadAngle = tiltZ * 2.2f
    val bx = cos(beadAngle) * radiusFactor
    val bz = sin(beadAngle) * radiusFactor
    val y1 = -bz * sx
    val z1 = bz * cx
    val x2 = bx * cz - y1 * sz
    val y2 = bx * sz + y1 * cz
    val (beadPt, _) = project(Vec3(x2, y2, z1))
    drawCircle(color = HoloIce.copy(alpha = 0.85f), radius = strokeWidth * 1.9f, center = beadPt)
}

private fun DrawScope.drawPinpointGlint(center: Offset, radius: Float, intensity: Float) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.92f * intensity),
                Color.White.copy(alpha = 0.26f * intensity),
                Color.Transparent
            ),
            center = center,
            radius = radius * 2.2f
        ),
        radius = radius * 2.2f,
        center = center
    )
}

@Composable
fun HolographicOrbBadge(
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    glowing: Boolean = false
) {
    val infinite = rememberInfiniteTransition(label = "emblem_glow")
    val glowPulse by infinite.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_pulse"
    )
    val corner = RoundedCornerShape((size.value * 0.28f).dp)

    Box(
        modifier = modifier
            .size(size)
            .drawBehind {
                if (glowing) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                HoloCyan.copy(alpha = 0.45f * glowPulse),
                                HoloViolet.copy(alpha = 0.25f * glowPulse),
                                Color.Transparent
                            )
                        ),
                        radius = this.size.maxDimension * 0.82f
                    )
                }
            }
            .clip(corner)
            .background(Color.Black)
            .border(
                width = if (glowing) 1.5.dp else 1.dp,
                brush = Brush.linearGradient(
                    listOf(
                        HoloIce.copy(alpha = 0.86f),
                        HoloCyan.copy(alpha = 0.72f),
                        HoloViolet.copy(alpha = 0.76f)
                    )
                ),
                shape = corner
            ),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_manan_emblem),
            contentDescription = stringResource(id = R.string.app_name),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
}
