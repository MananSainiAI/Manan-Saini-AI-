package com.example.core

import android.app.SearchManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.Settings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface JarvisCommandResult {
    data class Executed(
        val badge: String,
        val message: String,
        val speakText: String = message
    ) : JarvisCommandResult

    data class TriggerBriefing(
        val prompt: String
    ) : JarvisCommandResult

    data class ForwardToAi(
        val prompt: String
    ) : JarvisCommandResult
}

object JarvisTorchController {
    fun setTorch(context: Context, enable: Boolean): Result<Boolean> {
        return try {
            val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
                ?: return Result.failure(IllegalStateException("Camera service unavailable on this device."))
            val flashCameraId = cameraManager.cameraIdList.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return Result.failure(IllegalStateException("No flashlight hardware detected on this device."))
            cameraManager.setTorchMode(flashCameraId, enable)
            Result.success(enable)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

object JarvisCommandExecutor {
    private val TIMER_REGEX = Regex("(?:set\\s+(?:a\\s+)?timer(?:\\s+for)?|/timer)\\s+(\\d+)\\s*(s|sec|secs|second|seconds|m|min|mins|minute|minutes|h|hr|hrs|hour|hours)?", RegexOption.IGNORE_CASE)
    private val ALARM_REGEX = Regex("(?:set\\s+(?:an\\s+)?alarm(?:\\s+for)?|/alarm)\\s+(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?", RegexOption.IGNORE_CASE)
    private val SEARCH_REGEX = Regex("^(?:search\\s+(?:web\\s+)?(?:for\\s+)?|google\\s+)(.+)$", RegexOption.IGNORE_CASE)
    private val CALL_REGEX = Regex("^(?:call|dial)\\s+([+\\d\\s()-]{3,})$", RegexOption.IGNORE_CASE)

    fun launchTimer(context: Context, seconds: Int, label: String = "Jarvis Timer"): JarvisCommandResult.Executed {
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, seconds.coerceAtLeast(1))
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            val display = when {
                seconds >= 3600 -> "${seconds / 3600}h ${(seconds % 3600) / 60}m"
                seconds >= 60 -> "${seconds / 60}m"
                else -> "${seconds}s"
            }
            JarvisCommandResult.Executed(
                badge = "TIMER SET · $display",
                message = "Timer configured for $display.",
                speakText = "Timer set for $display."
            )
        } catch (_: ActivityNotFoundException) {
            JarvisCommandResult.Executed(
                badge = "CLOCK UNAVAILABLE",
                message = "No clock app is available to set a timer on this device."
            )
        }
    }

    fun openSettings(context: Context, action: String, label: String): JarvisCommandResult.Executed {
        return try {
            val intent = Intent(action).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            context.startActivity(intent)
            JarvisCommandResult.Executed(
                badge = "SYSTEM · $label",
                message = "Opening $label settings.",
                speakText = "Opening $label settings."
            )
        } catch (_: ActivityNotFoundException) {
            JarvisCommandResult.Executed(
                badge = "UNAVAILABLE",
                message = "Could not open $label settings on this device."
            )
        }
    }

    fun buildDailyBriefingPrompt(context: Context): String {
        val telemetry = DeviceTelemetryReader.read(context)
        val dateStr = SimpleDateFormat("EEEE, MMMM d, yyyy · HH:mm", Locale.getDefault()).format(Date())
        return buildString {
            appendLine("Deliver a sharp, high-authority J.A.R.V.I.S.-style tactical briefing for right now ($dateStr).")
            appendLine(telemetry.toPromptContext())
            appendLine("Include:")
            appendLine("1. Concise situational greeting & time check")
            appendLine("2. Device readiness assessment from the live telemetry above")
            appendLine("3. A focused 3-point execution priority protocol for peak productivity today")
            appendLine("4. One crisp motivational sign-off line. Keep it under 180 words and voice-friendly.")
        }
    }

    fun execute(context: Context, rawInput: String, currentTorchOn: Boolean, onTorchChanged: (Boolean) -> Unit): JarvisCommandResult {
        val text = rawInput.trim()
        val lower = text.lowercase(Locale.US)

        // Diagnostics
        if (lower == "/diag" || "system diagnostic" in lower || "run diagnostic" in lower || "device status" in lower || "battery status" in lower || "system status" in lower) {
            val snap = DeviceTelemetryReader.read(context)
            val msg = buildString {
                appendLine("**SYSTEM DIAGNOSTICS — ONLINE**")
                appendLine("- Power Core: **${snap.batteryPercent}%** (${snap.powerSource})")
                appendLine("- Memory Matrix: **${String.format(Locale.US, "%.1f / %.1f GB (%d%%)", snap.ramUsedGb, snap.ramTotalGb, snap.ramPercent)}**")
                appendLine("- Storage Free: **${String.format(Locale.US, "%.1f / %.1f GB", snap.storageFreeGb, snap.storageTotalGb)}**")
                appendLine("- Network Uplink: **${snap.networkLabel}**")
                appendLine("- Hardware: **${snap.deviceModel}** · Android ${snap.androidVersion}")
                append("- Sensors: Gyro ${if (snap.hasGyroscope) "ON" else "N/A"} · Accel ${if (snap.hasAccelerometer) "ON" else "N/A"} · Mag ${if (snap.hasMagnetometer) "ON" else "N/A"}")
            }
            return JarvisCommandResult.Executed(
                badge = "DIAGNOSTICS OK",
                message = msg,
                speakText = snap.toSpokenDiagnostics()
            )
        }

        // Daily tactical briefing
        if (lower == "/brief" || "briefing" in lower || "status report" in lower) {
            return JarvisCommandResult.TriggerBriefing(buildDailyBriefingPrompt(context))
        }

        // Flashlight / Torch control
        if (lower == "/torch on" || "flashlight on" in lower || "turn on flashlight" in lower || "turn on the light" in lower || "torch on" in lower || "lights on" in lower) {
            val res = JarvisTorchController.setTorch(context, true)
            return res.fold(
                onSuccess = {
                    onTorchChanged(true)
                    JarvisCommandResult.Executed(
                        badge = "TORCH ONLINE",
                        message = "Illumination array activated.",
                        speakText = "Flashlight engaged."
                    )
                },
                onFailure = { err ->
                    JarvisCommandResult.Executed(
                        badge = "TORCH UNAVAILABLE",
                        message = err.localizedMessage ?: "Flashlight unavailable on this device."
                    )
                }
            )
        }

        if (lower == "/torch off" || "flashlight off" in lower || "turn off flashlight" in lower || "turn off the light" in lower || "torch off" in lower || "lights off" in lower) {
            val res = JarvisTorchController.setTorch(context, false)
            return res.fold(
                onSuccess = {
                    onTorchChanged(false)
                    JarvisCommandResult.Executed(
                        badge = "TORCH OFFLINE",
                        message = "Illumination array powered down.",
                        speakText = "Flashlight deactivated."
                    )
                },
                onFailure = { err ->
                    JarvisCommandResult.Executed(
                        badge = "TORCH UNAVAILABLE",
                        message = err.localizedMessage ?: "Flashlight unavailable on this device."
                    )
                }
            )
        }

        // Timer
        TIMER_REGEX.find(text)?.let { match ->
            val value = match.groupValues[1].toIntOrNull() ?: 1
            val unit = match.groupValues[2].lowercase(Locale.US)
            val seconds = when {
                unit.startsWith("h") -> value * 3600
                unit.startsWith("s") -> value
                else -> value * 60
            }
            return launchTimer(context, seconds)
        }

        // Alarm
        ALARM_REGEX.find(text)?.let { match ->
            var hour = match.groupValues[1].toIntOrNull() ?: 7
            val minute = (match.groupValues[2].toIntOrNull() ?: 0).coerceIn(0, 59)
            val amPm = match.groupValues[3].lowercase(Locale.US)
            if (amPm == "pm" && hour in 1..11) hour += 12
            if (amPm == "am" && hour == 12) hour = 0
            hour = hour.coerceIn(0, 23)
            val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                putExtra(AlarmClock.EXTRA_HOUR, hour)
                putExtra(AlarmClock.EXTRA_MINUTES, minute)
                putExtra(AlarmClock.EXTRA_MESSAGE, "Jarvis Alarm")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return try {
                context.startActivity(intent)
                val formatted = String.format(Locale.US, "%02d:%02d", hour, minute)
                JarvisCommandResult.Executed(
                    badge = "ALARM SET · $formatted",
                    message = "Alarm scheduled for $formatted.",
                    speakText = "Alarm set for $formatted."
                )
            } catch (_: ActivityNotFoundException) {
                JarvisCommandResult.Executed(
                    badge = "CLOCK UNAVAILABLE",
                    message = "No clock app available to schedule an alarm."
                )
            }
        }

        // Quick Settings launchers
        when {
            "wifi setting" in lower || "wi-fi setting" in lower -> {
                return openSettings(context, Settings.ACTION_WIFI_SETTINGS, "WI-FI")
            }
            "bluetooth setting" in lower -> {
                return openSettings(context, Settings.ACTION_BLUETOOTH_SETTINGS, "BLUETOOTH")
            }
            "display setting" in lower || "brightness setting" in lower -> {
                return openSettings(context, Settings.ACTION_DISPLAY_SETTINGS, "DISPLAY")
            }
            "open settings" in lower -> {
                return openSettings(context, Settings.ACTION_SETTINGS, "SETTINGS")
            }
        }

        // Web search
        SEARCH_REGEX.find(text)?.let { match ->
            val query = match.groupValues[1].trim()
            val intent = Intent(Intent.ACTION_WEB_SEARCH).apply {
                putExtra(SearchManager.QUERY, query)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return try {
                context.startActivity(intent)
                JarvisCommandResult.Executed(
                    badge = "WEB UPLINK",
                    message = "Searching web for \"$query\".",
                    speakText = "Searching for $query."
                )
            } catch (_: ActivityNotFoundException) {
                JarvisCommandResult.ForwardToAi(text)
            }
        }

        // Phone dialer (safe ACTION_DIAL, no CALL_PHONE permission)
        CALL_REGEX.find(text)?.let { match ->
            val number = match.groupValues[1].trim()
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return try {
                context.startActivity(intent)
                JarvisCommandResult.Executed(
                    badge = "DIALER READY",
                    message = "Opening dialer for $number.",
                    speakText = "Preparing call to $number."
                )
            } catch (_: ActivityNotFoundException) {
                JarvisCommandResult.Executed(
                    badge = "DIALER UNAVAILABLE",
                    message = "Phone dialer is unavailable on this device."
                )
            }
        }

        return JarvisCommandResult.ForwardToAi(text)
    }
}
