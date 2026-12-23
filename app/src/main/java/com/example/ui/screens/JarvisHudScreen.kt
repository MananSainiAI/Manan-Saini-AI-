package com.example.ui.screens

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.Settings
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.DeviceTelemetryReader
import com.example.core.JarvisCommandExecutor
import com.example.core.JarvisCommandResult
import com.example.core.JarvisTorchController
import com.example.data.UserPreferences
import com.example.ui.JarvisHudState
import com.example.ui.components.ArcReactorCore
import com.example.ui.components.HolographicOrbBadge
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.MarkdownText
import com.example.ui.components.MotionTilt
import com.example.ui.components.ReactorState
import com.example.ui.components.VoiceSpeaker
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.GlassStrokeCyan
import com.example.ui.theme.GlassStrokeSubtle
import com.example.ui.theme.HoloCyan
import com.example.ui.theme.HoloIce
import com.example.ui.theme.HoloMint
import com.example.ui.theme.HoloSapphire
import com.example.ui.theme.HoloViolet
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
fun JarvisHudScreen(
    hudState: JarvisHudState,
    preferences: UserPreferences,
    torchOn: Boolean,
    autoSpeakEnabled: Boolean,
    jarvisVoiceEnabled: Boolean,
    speaker: VoiceSpeaker,
    tilt: MotionTilt,
    onTorchChanged: (Boolean) -> Unit,
    onToggleAutoSpeak: () -> Unit,
    onToggleJarvisVoice: () -> Unit,
    onLocalCommandResult: (command: String, badge: String, message: String, speakText: String) -> Unit,
    onRunAiCommand: (displayCommand: String, aiPrompt: String, statusBadge: String) -> Unit,
    onStopTask: () -> Unit,
    onOpenInChat: (String) -> Unit,
    onVoiceUnavailable: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val lighting = preferences.lightingIntensity.toFloat()
    val speakingId by speaker.speakingId

    var telemetry by remember { mutableStateOf(DeviceTelemetryReader.read(context)) }
    var clockText by remember { mutableStateOf("") }
    var dateText by remember { mutableStateOf("") }
    var commandInput by remember { mutableStateOf("") }

    LaunchedEffect(jarvisVoiceEnabled) {
        speaker.setJarvisProfile(jarvisVoiceEnabled)
    }

    // Live hardware telemetry + chronometer ticker (2s telemetry, 1s clock)
    LaunchedEffect(Unit) {
        val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
        val dateFmt = SimpleDateFormat("EEE · MMM d", Locale.getDefault())
        var tick = 0
        while (true) {
            val now = Date()
            clockText = timeFmt.format(now)
            dateText = dateFmt.format(now).uppercase(Locale.getDefault())
            if (tick % 2 == 0) {
                telemetry = DeviceTelemetryReader.read(context)
            }
            tick++
            delay(1000L)
        }
    }

    // Auto-speak completed Jarvis responses
    LaunchedEffect(hudState.spokenSequenceId) {
        if (hudState.spokenSequenceId > 0L && autoSpeakEnabled && hudState.lastSpokenText.isNotBlank()) {
            speaker.speakText("jarvis_${hudState.spokenSequenceId}", hudState.lastSpokenText)
        }
    }

    fun dispatchCommand(rawText: String) {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return
        when (val result = JarvisCommandExecutor.execute(context, trimmed, torchOn, onTorchChanged)) {
            is JarvisCommandResult.Executed -> {
                onLocalCommandResult(trimmed, result.badge, result.message, result.speakText)
            }
            is JarvisCommandResult.TriggerBriefing -> {
                onRunAiCommand("Tactical Briefing", result.prompt, "BRIEFING SYNC")
            }
            is JarvisCommandResult.ForwardToAi -> {
                onRunAiCommand(result.prompt, result.prompt, "NEURAL SYNC")
            }
        }
    }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (spoken.isNotEmpty()) {
                dispatchCommand(spoken)
            }
        }
    }

    fun launchVoice() {
        if (speakingId != null) {
            speaker.stop()
            return
        }
        if (hudState.isProcessing) {
            onStopTask()
            return
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "J.A.R.V.I.S. listening...")
        }
        try {
            speechLauncher.launch(intent)
        } catch (_: ActivityNotFoundException) {
            onVoiceUnavailable()
        }
    }

    val reactorState = when {
        hudState.errorMessage != null -> ReactorState.ERROR
        hudState.isProcessing -> ReactorState.THINKING
        speakingId != null -> ReactorState.SPEAKING
        else -> ReactorState.STANDBY
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Stark HUD Header with live chronometer & voice status
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HolographicOrbBadge(size = 42.dp, glowing = reactorState != ReactorState.STANDBY)
                    Column {
                        Text(
                            text = "J.A.R.V.I.S. HUD",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontFamily = JetBrainsMonoFontFamily
                            ),
                            color = HoloIce
                        )
                        Text(
                            text = hudState.statusBadge,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily
                            ),
                            color = when (reactorState) {
                                ReactorState.SPEAKING -> HoloMint
                                ReactorState.THINKING -> HoloViolet
                                ReactorState.ERROR -> ErrorCrimson
                                ReactorState.STANDBY -> HoloCyan
                            }
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = clockText.ifEmpty { "--:--:--" },
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFamily = JetBrainsMonoFontFamily
                        ),
                        color = HoloCyan
                    )
                    Text(
                        text = dateText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily
                        ),
                        color = InkMuted
                    )
                }
            }
        }

        // Interactive Arc Reactor Voice Core
        item {
            LiquidGlassSurface(
                tilt = tilt,
                lightingIntensity = lighting,
                accentColor = when (reactorState) {
                    ReactorState.SPEAKING -> HoloMint
                    ReactorState.THINKING -> HoloViolet
                    ReactorState.ERROR -> ErrorCrimson
                    ReactorState.STANDBY -> HoloCyan
                },
                elevated = true,
                shape = RoundedCornerShape(30.dp),
                contentPadding = 16.dp,
                interactiveRipple = false,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ArcReactorCore(
                        state = reactorState,
                        tilt = tilt,
                        lightingIntensity = lighting,
                        hapticsEnabled = preferences.hapticsEnabled,
                        size = 248.dp,
                        onTap = { launchVoice() },
                        modifier = Modifier.testTag("jarvis_arc_reactor")
                    )
                    Text(
                        text = reactorState.statusLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = HoloIce
                    )

                    // Direct command input bar (supports voice-free emulators & quick commands)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color(0x28040814))
                            .border(1.dp, GlassStrokeSubtle, RoundedCornerShape(20.dp))
                            .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp)
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            if (commandInput.isEmpty()) {
                                Text(
                                    text = "Command: \"timer 5m\", \"torch on\", \"briefing\"...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = commandInput,
                                onValueChange = { commandInput = it },
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = InkPrimary),
                                cursorBrush = SolidColor(HoloCyan),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("jarvis_command_input")
                            )
                        }
                        IconButton(
                            onClick = {
                                val cmd = commandInput
                                commandInput = ""
                                dispatchCommand(cmd)
                            },
                            enabled = commandInput.isNotBlank(),
                            modifier = Modifier.testTag("jarvis_command_send")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Execute command",
                                tint = if (commandInput.isNotBlank()) HoloCyan else InkMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        // Live Response / Action Output Console
        if (hudState.responseText.isNotBlank() || hudState.errorMessage != null) {
            item {
                LiquidGlassSurface(
                    tilt = tilt,
                    lightingIntensity = lighting,
                    accentColor = if (hudState.errorMessage != null) ErrorCrimson else HoloMint,
                    shape = RoundedCornerShape(24.dp),
                    contentPadding = 16.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = hudState.lastCommand.ifBlank { "J.A.R.V.I.S." }.uppercase(Locale.US),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily
                                ),
                                color = if (hudState.errorMessage != null) ErrorCrimson else HoloMint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (hudState.responseText.isNotBlank()) {
                                Row {
                                    IconButton(
                                        onClick = { speaker.toggleSpeak("jarvis_replay", hudState.responseText) }
                                    ) {
                                        Icon(
                                            imageVector = if (speakingId != null) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                            contentDescription = "Read response aloud",
                                            tint = HoloCyan,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { clipboard.setText(AnnotatedString(hudState.responseText)) }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.ContentCopy,
                                            contentDescription = "Copy response",
                                            tint = InkSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onOpenInChat(hudState.lastCommand.ifBlank { hudState.responseText.take(120) }) }
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                            contentDescription = "Continue in Chat",
                                            tint = HoloIce,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (hudState.errorMessage != null) {
                            Text(
                                text = hudState.errorMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ErrorCrimson
                            )
                        } else {
                            MarkdownText(markdown = hudState.responseText)
                        }
                    }
                }
            }
        }

        // Tactical Quick Actions Console
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "TACTICAL PROTOCOLS",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = HoloCyan
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TacticalButton(
                        label = "Daily Briefing",
                        subtitle = "Live AI report",
                        icon = Icons.Rounded.RecordVoiceOver,
                        accent = HoloCyan,
                        active = false,
                        onClick = {
                            onRunAiCommand(
                                "Tactical Briefing",
                                JarvisCommandExecutor.buildDailyBriefingPrompt(context),
                                "BRIEFING SYNC"
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("jarvis_briefing_button")
                    )
                    TacticalButton(
                        label = "Diagnostics",
                        subtitle = "Hardware sweep",
                        icon = Icons.Rounded.Radar,
                        accent = HoloMint,
                        active = false,
                        onClick = { dispatchCommand("/diag") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("jarvis_diag_button")
                    )
                    TacticalButton(
                        label = if (torchOn) "Torch ON" else "Torch OFF",
                        subtitle = "Illumination",
                        icon = if (torchOn) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                        accent = if (torchOn) HoloIce else HoloViolet,
                        active = torchOn,
                        onClick = {
                            val next = !torchOn
                            JarvisTorchController.setTorch(context, next).fold(
                                onSuccess = {
                                    onTorchChanged(next)
                                    onLocalCommandResult(
                                        if (next) "TORCH ON" else "TORCH OFF",
                                        if (next) "TORCH ONLINE" else "TORCH OFFLINE",
                                        if (next) "Illumination array activated." else "Illumination array powered down.",
                                        if (next) "Flashlight engaged." else "Flashlight deactivated."
                                    )
                                },
                                onFailure = { err ->
                                    onLocalCommandResult(
                                        "TORCH",
                                        "UNAVAILABLE",
                                        err.localizedMessage ?: "No flashlight hardware detected.",
                                        ""
                                    )
                                }
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("jarvis_torch_button")
                    )
                }

                // Quick Timer + Settings Row
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val chips = listOf(
                        Triple("5m Timer", Icons.Rounded.Timer) {
                            val res = JarvisCommandExecutor.launchTimer(context, 300, "Jarvis 5m Focus")
                            onLocalCommandResult("TIMER · 5M", res.badge, res.message, res.speakText)
                        },
                        Triple("15m Timer", Icons.Rounded.Timer) {
                            val res = JarvisCommandExecutor.launchTimer(context, 900, "Jarvis 15m Sprint")
                            onLocalCommandResult("TIMER · 15M", res.badge, res.message, res.speakText)
                        },
                        Triple("25m Focus", Icons.Rounded.Timer) {
                            val res = JarvisCommandExecutor.launchTimer(context, 1500, "Pomodoro Focus")
                            onLocalCommandResult("TIMER · 25M", res.badge, res.message, res.speakText)
                        },
                        Triple("Wi-Fi", Icons.Rounded.Wifi) {
                            val res = JarvisCommandExecutor.openSettings(context, Settings.ACTION_WIFI_SETTINGS, "WI-FI")
                            onLocalCommandResult("SETTINGS", res.badge, res.message, res.speakText)
                        },
                        Triple("Bluetooth", Icons.Rounded.Bluetooth) {
                            val res = JarvisCommandExecutor.openSettings(context, Settings.ACTION_BLUETOOTH_SETTINGS, "BLUETOOTH")
                            onLocalCommandResult("SETTINGS", res.badge, res.message, res.speakText)
                        },
                        Triple("Display", Icons.Rounded.Brightness6) {
                            val res = JarvisCommandExecutor.openSettings(context, Settings.ACTION_DISPLAY_SETTINGS, "DISPLAY")
                            onLocalCommandResult("SETTINGS", res.badge, res.message, res.speakText)
                        }
                    )
                    items(chips) { (label, icon, action) ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0x18FFFFFF))
                                .border(1.dp, GlassStrokeSubtle, RoundedCornerShape(16.dp))
                                .clickable(onClick = action)
                                .padding(horizontal = 14.dp)
                        ) {
                            Icon(icon, contentDescription = null, tint = HoloCyan, modifier = Modifier.size(16.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = HoloIce
                            )
                        }
                    }
                }
            }
        }

        // Live Real Hardware Telemetry Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "LIVE TELEMETRY · ${telemetry.deviceModel.uppercase(Locale.US)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = HoloCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TelemetryTile(
                        title = "POWER CORE",
                        value = "${telemetry.batteryPercent}%",
                        detail = telemetry.powerSource,
                        icon = if (telemetry.isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                        accent = if (telemetry.batteryPercent <= 20) ErrorCrimson else HoloMint,
                        tilt = tilt,
                        lighting = lighting,
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryTile(
                        title = "MEMORY",
                        value = "${telemetry.ramPercent}%",
                        detail = String.format(Locale.US, "%.1f/%.1f GB", telemetry.ramUsedGb, telemetry.ramTotalGb),
                        icon = Icons.Rounded.Memory,
                        accent = HoloCyan,
                        tilt = tilt,
                        lighting = lighting,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TelemetryTile(
                        title = "STORAGE FREE",
                        value = String.format(Locale.US, "%.1f GB", telemetry.storageFreeGb),
                        detail = String.format(Locale.US, "of %.0f GB", telemetry.storageTotalGb),
                        icon = Icons.Rounded.Storage,
                        accent = HoloSapphire,
                        tilt = tilt,
                        lighting = lighting,
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryTile(
                        title = "UPLINK",
                        value = telemetry.networkLabel,
                        detail = "UP ${telemetry.uptimeLabel}",
                        icon = if (telemetry.isOnline) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                        accent = if (telemetry.isOnline) HoloViolet else ErrorCrimson,
                        tilt = tilt,
                        lighting = lighting,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Voice Profile Settings
        item {
            LiquidGlassSurface(
                tilt = tilt,
                lightingIntensity = lighting * 0.85f,
                shape = RoundedCornerShape(24.dp),
                contentPadding = 16.dp,
                interactiveRipple = false,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "VOICE INTERFACE",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = HoloCyan
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Auto-speak AI replies",
                                style = MaterialTheme.typography.titleSmall,
                                color = InkPrimary
                            )
                            Text(
                                text = "Voice responses automatically after generation",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkMuted
                            )
                        }
                        Switch(
                            checked = autoSpeakEnabled,
                            onCheckedChange = { onToggleAutoSpeak() },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color(0xFF041021),
                                checkedTrackColor = HoloMint
                            ),
                            modifier = Modifier.testTag("jarvis_auto_speak_switch")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "British butler voice cadence",
                                style = MaterialTheme.typography.titleSmall,
                                color = InkPrimary
                            )
                            Text(
                                text = "Uses en-GB TTS voice when available on device",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkMuted
                            )
                        }
                        Switch(
                            checked = jarvisVoiceEnabled,
                            onCheckedChange = { onToggleJarvisVoice() },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color(0xFF041021),
                                checkedTrackColor = HoloCyan
                            ),
                            modifier = Modifier.testTag("jarvis_voice_profile_switch")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TacticalButton(
    label: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(
                if (active) {
                    Brush.linearGradient(listOf(accent.copy(alpha = 0.42f), HoloCyan.copy(alpha = 0.24f)))
                } else {
                    Brush.linearGradient(listOf(Color(0x1EFFFFFF), Color(0x0EFFFFFF)))
                }
            )
            .border(1.dp, if (active) GlassStrokeCyan else GlassStrokeSubtle, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = accent,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = HoloIce,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = InkMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TelemetryTile(
    title: String,
    value: String,
    detail: String,
    icon: ImageVector,
    accent: Color,
    tilt: MotionTilt,
    lighting: Float,
    modifier: Modifier = Modifier
) {
    LiquidGlassSurface(
        tilt = tilt,
        lightingIntensity = lighting * 0.85f,
        accentColor = accent,
        shape = RoundedCornerShape(20.dp),
        contentPadding = 12.dp,
        interactiveRipple = false,
        modifier = modifier
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = InkMuted,
                    maxLines = 1
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontFamily = JetBrainsMonoFontFamily
                ),
                color = HoloIce,
                maxLines = 1
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                maxLines = 1
            )
        }
    }
}
