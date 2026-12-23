package com.example.ui.components

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.abs

@Immutable
data class MotionTilt(
    val x: Float = 0f,
    val y: Float = 0f,
    val z: Float = 1f,
    val sensorActive: Boolean = false
)

@Stable
class MotionTiltHolder {
    private val _state = mutableStateOf(MotionTilt())
    val state: State<MotionTilt> = _state

    fun update(tilt: MotionTilt) {
        _state.value = tilt
    }
}

@Composable
fun rememberDeviceMotionTilt(enabled: Boolean = true): State<MotionTilt> {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val holder = remember { MotionTiltHolder() }
    val enabledState by rememberUpdatedState(enabled)

    DisposableEffect(context, lifecycleOwner, enabled) {
        if (!enabledState) {
            holder.update(MotionTilt(0f, 0f, 1f, sensorActive = false))
            return@DisposableEffect onDispose { }
        }

        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val gravitySensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val gyroSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

        if (sensorManager == null || gravitySensor == null) {
            holder.update(MotionTilt(0f, 0f, 1f, sensorActive = false))
            return@DisposableEffect onDispose { }
        }

        var smoothX = 0f
        var smoothY = 0f
        var smoothZ = 1f
        var gyroBoostX = 0f
        var gyroBoostY = 0f

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_GRAVITY, Sensor.TYPE_ACCELEROMETER -> {
                        val normX = (-event.values[0] / SensorManager.GRAVITY_EARTH).coerceIn(-1f, 1f)
                        val normY = (event.values[1] / SensorManager.GRAVITY_EARTH).coerceIn(-1f, 1f)
                        val normZ = (event.values[2] / SensorManager.GRAVITY_EARTH).coerceIn(-1f, 1f)
                        val alpha = 0.14f
                        smoothX += (normX - smoothX) * alpha
                        smoothY += (normY - smoothY) * alpha
                        smoothZ += (normZ - smoothZ) * alpha
                    }
                    Sensor.TYPE_GYROSCOPE -> {
                        gyroBoostX = (gyroBoostX * 0.78f + event.values[1] * 0.12f).coerceIn(-0.4f, 0.4f)
                        gyroBoostY = (gyroBoostY * 0.78f + event.values[0] * 0.12f).coerceIn(-0.4f, 0.4f)
                    }
                }
                val outX = (smoothX + gyroBoostX).coerceIn(-1f, 1f)
                val outY = (smoothY + gyroBoostY).coerceIn(-1f, 1f)
                val prev = holder.state.value
                if (!prev.sensorActive ||
                    abs(outX - prev.x) > 0.008f ||
                    abs(outY - prev.y) > 0.008f
                ) {
                    holder.update(MotionTilt(x = outX, y = outY, z = smoothZ, sensorActive = true))
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        fun register() {
            sensorManager.registerListener(listener, gravitySensor, SensorManager.SENSOR_DELAY_GAME)
            gyroSensor?.let {
                sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_GAME)
            }
        }

        fun unregister() {
            sensorManager.unregisterListener(listener)
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> register()
                Lifecycle.Event.ON_PAUSE -> unregister()
                else -> Unit
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            register()
        }

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            unregister()
        }
    }

    return holder.state
}
