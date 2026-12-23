package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import com.example.ui.theme.HoloCyan
import com.example.ui.theme.HoloIce
import com.example.ui.theme.HoloMint
import com.example.ui.theme.HoloSapphire
import com.example.ui.theme.HoloViolet
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private data class FluidRipple(
    val x: Float,
    val y: Float,
    val age: Float,
    val strength: Float,
    val hueIndex: Int
)

private data class FluidTrailNode(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val age: Float
)

/**
 * Ambient multi-touch fluid physics overlay that observes pointer gestures non-destructively
 * (Final/Initial unconsumed pass) so every tap, swipe, and drag across the liquid glass UI
 * leaves silky chromatic ripples and viscous light trails beneath the user's fingertips.
 */
@Composable
fun LiquidFluidOverlay(
    tilt: MotionTilt,
    lightingIntensity: Float = 0.9f,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val ripples = remember { mutableStateListOf<FluidRipple>() }
    val trail = remember { mutableStateListOf<FluidTrailNode>() }
    var lastFrame by remember { mutableLongStateOf(0L) }
    var hueCounter by remember { mutableStateOf(0) }
    val clamped = lightingIntensity.coerceIn(0.25f, 1f)
    val latestTilt by rememberUpdatedState(tilt)

    LaunchedEffect(enabled) {
        if (!enabled) {
            ripples.clear()
            trail.clear()
            return@LaunchedEffect
        }
        lastFrame = 0L
        while (true) {
            withFrameNanos { nanos ->
                if (lastFrame == 0L) {
                    lastFrame = nanos
                } else {
                    val dt = ((nanos - lastFrame) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                    lastFrame = nanos

                    for (i in ripples.indices.reversed()) {
                        val r = ripples[i]
                        val nextAge = r.age + dt
                        if (nextAge > 1.25f) {
                            ripples.removeAt(i)
                        } else {
                            ripples[i] = r.copy(age = nextAge)
                        }
                    }

                    for (i in trail.indices.reversed()) {
                        val node = trail[i]
                        val nextAge = node.age + dt
                        if (nextAge > 0.65f) {
                            trail.removeAt(i)
                        } else {
                            // Apply gentle gravity tilt drift + viscous fluid damping
                            trail[i] = node.copy(
                                x = node.x + (node.vx + latestTilt.x * 26f) * dt,
                                y = node.y + (node.vy + latestTilt.y * 26f) * dt,
                                vx = node.vx * 0.90f,
                                vy = node.vy * 0.90f,
                                age = nextAge
                            )
                        }
                    }
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (enabled) {
                    Modifier.pointerInput(Unit) {
                        awaitEachGesture {
                            var lastPos: Offset? = null
                            while (true) {
                                val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                                val pressed = event.changes.filter { it.pressed }
                                if (pressed.isEmpty()) break
                                for (change in pressed) {
                                    val pos = change.position
                                    val prev = lastPos ?: pos
                                    val dx = pos.x - prev.x
                                    val dy = pos.y - prev.y
                                    val speed = hypot(dx, dy)
                                    if (lastPos == null) {
                                        if (ripples.size < 10) {
                                            ripples.add(
                                                FluidRipple(pos.x, pos.y, 0f, 1f, hueCounter++)
                                            )
                                        }
                                    } else if (speed > 6f && trail.size < 42) {
                                        trail.add(
                                            FluidTrailNode(
                                                x = pos.x,
                                                y = pos.y,
                                                vx = dx * 2.4f,
                                                vy = dy * 2.4f,
                                                age = 0f
                                            )
                                        )
                                        if (speed > 34f && ripples.size < 12) {
                                            ripples.add(
                                                FluidRipple(pos.x, pos.y, 0f, 0.65f, hueCounter++)
                                            )
                                        }
                                    }
                                    lastPos = pos
                                }
                            }
                        }
                    }
                } else {
                    Modifier
                }
            )
    ) {
        content()

        if (enabled) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                // Viscous glowing fluid ribbon trail following dragged fingertips
                for (i in 1 until trail.size) {
                    val prev = trail[i - 1]
                    val curr = trail[i]
                    val jump = hypot(curr.x - prev.x, curr.y - prev.y)
                    if (jump < 160f) {
                        val life = (1f - curr.age / 0.65f).coerceIn(0f, 1f)
                        val color = if (i % 2 == 0) HoloCyan else HoloViolet
                        drawLine(
                            color = color.copy(alpha = life * 0.24f * clamped),
                            start = Offset(prev.x, prev.y),
                            end = Offset(curr.x, curr.y),
                            strokeWidth = 28f * life,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = HoloIce.copy(alpha = life * 0.34f * clamped),
                            start = Offset(prev.x, prev.y),
                            end = Offset(curr.x, curr.y),
                            strokeWidth = 5f * life,
                            cap = StrokeCap.Round
                        )
                    }
                }

                // Dual concentric prismatic touch ripples
                for (r in ripples) {
                    val p = (r.age / 1.25f).coerceIn(0f, 1f)
                    val ease = 1f - (1f - p) * (1f - p)
                    val alpha = (1f - p) * 0.38f * r.strength * clamped
                    val radius = 16f + ease * 195f
                    val primary = when (r.hueIndex % 3) {
                        0 -> HoloCyan
                        1 -> HoloViolet
                        else -> HoloMint
                    }
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                primary.copy(alpha = alpha * 0.34f),
                                Color.Transparent
                            ),
                            center = Offset(r.x, r.y),
                            radius = radius
                        ),
                        radius = radius,
                        center = Offset(r.x, r.y)
                    )
                    drawCircle(
                        color = primary.copy(alpha = alpha * 0.85f),
                        radius = radius * 0.78f,
                        center = Offset(r.x, r.y),
                        style = Stroke(width = (3.2f * (1f - p)).coerceAtLeast(0.7f))
                    )
                }
            }
        }
    }
}

/**
 * Interactive coupled 36-node spring-damper liquid glass membrane playground.
 * Users can stretch, flick, and distort the iridescent fluid droplet directly with fingertips.
 */
@Composable
fun FluidMembraneSandbox(
    tilt: MotionTilt,
    lightingIntensity: Float = 0.92f,
    modifier: Modifier = Modifier,
    onVelocityChanged: ((Float) -> Unit)? = null
) {
    val nodeCount = 36
    val offsets = remember { FloatArray(nodeCount) { 0f } }
    val velocities = remember { FloatArray(nodeCount) { 0f } }
    var time by remember { mutableStateOf(0f) }
    var lastFrame by remember { mutableLongStateOf(0L) }
    var viewSize by remember { mutableStateOf(IntSize.Zero) }
    var centerX by remember { mutableStateOf(0f) }
    var centerY by remember { mutableStateOf(0f) }
    var centerVx by remember { mutableStateOf(0f) }
    var centerVy by remember { mutableStateOf(0f) }
    var pointerPos by remember { mutableStateOf<Offset?>(null) }

    var lastReportedVelocity by remember { mutableStateOf(-1f) }
    val latestTilt by rememberUpdatedState(tilt)
    LaunchedEffect(Unit) {
        lastFrame = 0L
        while (true) {
            withFrameNanos { nanos ->
                if (lastFrame == 0L) {
                    lastFrame = nanos
                } else {
                    val dt = ((nanos - lastFrame) / 1_000_000_000f).coerceIn(0.001f, 0.033f)
                    lastFrame = nanos
                    time += dt

                    val w = viewSize.width.toFloat().coerceAtLeast(1f)
                    val h = viewSize.height.toFloat().coerceAtLeast(1f)
                    val restCx = w * 0.5f + latestTilt.x * w * 0.14f
                    val restCy = h * 0.5f + latestTilt.y * h * 0.14f

                    val ptr = pointerPos
                    val targetCx = ptr?.x ?: restCx
                    val targetCy = ptr?.y ?: restCy
                    val springK = if (ptr != null) 42f else 28f
                    val damping = if (ptr != null) 0.80f else 0.86f

                    centerVx = (centerVx + (targetCx - centerX) * springK * dt) * damping
                    centerVy = (centerVy + (targetCy - centerY) * springK * dt) * damping
                    centerX += centerVx * dt
                    centerY += centerVy * dt

                    // Coupled elastic ring wave equation (surface tension between neighboring nodes)
                    for (i in 0 until nodeCount) {
                        val prev = offsets[(i - 1 + nodeCount) % nodeCount]
                        val next = offsets[(i + 1) % nodeCount]
                        val curr = offsets[i]
                        val harmonic = sin(time * 2.4f + i * 0.52f) * 0.035f
                        val tensionForce = (prev + next - 2f * curr) * 85f
                        val restoreForce = (harmonic - curr) * 32f
                        velocities[i] = (velocities[i] + (tensionForce + restoreForce) * dt) * 0.90f
                    }
                    for (i in 0 until nodeCount) {
                        offsets[i] = (offsets[i] + velocities[i] * dt).coerceIn(-0.42f, 0.42f)
                    }

                    val speedNorm = (hypot(centerVx, centerVy) / 900f).coerceIn(0f, 1f)
                    if (kotlin.math.abs(speedNorm - lastReportedVelocity) >= 0.02f) {
                        lastReportedVelocity = speedNorm
                        onVelocityChanged?.invoke(speedNorm)
                    }
                }
            }
        }
    }

    val clamped = lightingIntensity.coerceIn(0.25f, 1f)
    Canvas(
        modifier = modifier
            .onSizeChanged { newSize ->
                viewSize = newSize
                if (centerX == 0f && centerY == 0f) {
                    centerX = newSize.width * 0.5f
                    centerY = newSize.height * 0.5f
                }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    while (true) {
                        val event = awaitPointerEvent()
                        val active = event.changes.firstOrNull { it.pressed }
                        if (active == null) {
                            pointerPos = null
                            break
                        }
                        val pos = active.position
                        pointerPos = pos
                        val angle = atan2(pos.y - centerY, pos.x - centerX)
                        val normAngle = ((angle + 2f * PI.toFloat()) % (2f * PI.toFloat()))
                        val idx = ((normAngle / (2f * PI.toFloat())) * nodeCount).toInt() % nodeCount
                        velocities[idx] += 3.8f
                        velocities[(idx + 1) % nodeCount] += 1.9f
                        velocities[(idx - 1 + nodeCount) % nodeCount] += 1.9f
                        active.consume()
                    }
                }
            }
    ) {
        val baseR = size.minDimension * 0.28f
        val path = Path()
        val pts = Array(nodeCount) { i ->
            val a = (i.toFloat() / nodeCount.toFloat()) * 2f * PI.toFloat()
            val r = baseR * (1f + offsets[i])
            Offset(centerX + cos(a) * r, centerY + sin(a) * r)
        }

        // Smooth closed quadratic spline membrane
        val firstMid = Offset((pts[nodeCount - 1].x + pts[0].x) * 0.5f, (pts[nodeCount - 1].y + pts[0].y) * 0.5f)
        path.moveTo(firstMid.x, firstMid.y)
        for (i in 0 until nodeCount) {
            val curr = pts[i]
            val next = pts[(i + 1) % nodeCount]
            val mid = Offset((curr.x + next.x) * 0.5f, (curr.y + next.y) * 0.5f)
            path.quadraticTo(curr.x, curr.y, mid.x, mid.y)
        }
        path.close()

        // Outer ambient bloom
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    HoloCyan.copy(alpha = 0.28f * clamped),
                    HoloViolet.copy(alpha = 0.16f * clamped),
                    Color.Transparent
                ),
                center = Offset(centerX, centerY),
                radius = baseR * 1.95f
            ),
            radius = baseR * 1.95f,
            center = Offset(centerX, centerY)
        )

        // Liquid crystal membrane fill
        drawPath(
            path = path,
            brush = Brush.radialGradient(
                colors = listOf(
                    HoloIce.copy(alpha = 0.62f * clamped),
                    HoloCyan.copy(alpha = 0.36f * clamped),
                    HoloSapphire.copy(alpha = 0.26f * clamped),
                    HoloViolet.copy(alpha = 0.32f * clamped)
                ),
                center = Offset(centerX - baseR * 0.28f + tilt.x * 24f, centerY - baseR * 0.28f + tilt.y * 24f),
                radius = baseR * 1.35f
            )
        )

        // Prismatic hairline contour
        drawPath(
            path = path,
            brush = Brush.sweepGradient(
                colors = listOf(HoloIce, HoloCyan, HoloSapphire, HoloViolet, HoloIce),
                center = Offset(centerX, centerY)
            ),
            style = Stroke(width = 3.2f)
        )
    }
}
