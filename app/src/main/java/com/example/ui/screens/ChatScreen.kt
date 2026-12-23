package com.example.ui.screens

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.JarvisCommandExecutor
import com.example.core.JarvisCommandResult
import com.example.data.AiMode
import com.example.data.CURATED_STARTER_PROMPTS
import com.example.data.ChatMessage
import com.example.data.SLASH_COMMANDS
import com.example.data.UiState
import com.example.data.UserPreferences
import com.example.ui.ActiveGenerationState
import com.example.ui.components.HolographicOrbBadge
import com.example.ui.components.HolographicSphere
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.MarkdownText
import com.example.ui.components.MotionTilt
import com.example.ui.components.SphereActivityState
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
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
fun ChatScreen(
    messagesState: UiState<List<ChatMessage>>,
    generationState: ActiveGenerationState,
    preferences: UserPreferences,
    attachedImageUri: android.net.Uri?,
    followUpSuggestions: List<String>,
    autoSpeakEnabled: Boolean,
    jarvisVoiceEnabled: Boolean,
    torchOn: Boolean,
    sharedSpeaker: VoiceSpeaker,
    tilt: MotionTilt,
    onSendPrompt: (String) -> Unit,
    onStopGeneration: () -> Unit,
    onRegenerate: () -> Unit,
    onSelectMode: (AiMode) -> Unit,
    onAttachImage: (android.net.Uri) -> Unit,
    onClearAttachment: () -> Unit,
    onDismissError: () -> Unit,
    onToggleAutoSpeak: () -> Unit,
    onTorchChanged: (Boolean) -> Unit,
    onSystemNotice: (String) -> Unit,
    onVoiceUnavailable: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val listState = rememberLazyListState()
    val speaker = sharedSpeaker
    val speakingId by speaker.speakingId

    LaunchedEffect(jarvisVoiceEnabled) {
        speaker.setJarvisProfile(jarvisVoiceEnabled)
    }

    var composerText by remember { mutableStateOf("") }
    var wasGenerating by remember { mutableStateOf(false) }
    var lastAutoSpokenMsgId by remember { mutableStateOf<String?>(null) }
    val lighting = preferences.lightingIntensity.toFloat()
    val messages = (messagesState as? UiState.Success)?.data.orEmpty()
    val isGenerating = generationState.isThinking || generationState.streamingText.isNotEmpty()
    var generationElapsedMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(isGenerating) {
        if (isGenerating) {
            val start = System.currentTimeMillis()
            generationElapsedMs = 0L
            while (true) {
                generationElapsedMs = System.currentTimeMillis() - start
                delay(100L)
            }
        } else {
            generationElapsedMs = 0L
        }
    }
    val elapsedSec = (generationElapsedMs / 1000f).coerceAtLeast(0.1f)
    val estimatedTokensPerSec = if (generationState.streamingText.isNotEmpty()) {
        ((generationState.streamingText.length / 4f) / elapsedSec).toInt().coerceAtLeast(1)
    } else {
        0
    }

    // Automatically speak freshly finished AI replies when Jarvis auto-speak is enabled
    LaunchedEffect(isGenerating, messages.size, autoSpeakEnabled) {
        if (isGenerating) {
            wasGenerating = true
        } else if (wasGenerating) {
            wasGenerating = false
            val newestModel = messages.lastOrNull { !it.isUser }
            if (autoSpeakEnabled && newestModel != null && newestModel.id != lastAutoSpokenMsgId) {
                lastAutoSpokenMsgId = newestModel.id
                speaker.speakText(newestModel.id, newestModel.text)
            }
        }
    }

    fun submitInput(raw: String) {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() && attachedImageUri == null) {
            onSendPrompt(raw)
            return
        }
        if (trimmed.isNotEmpty() && attachedImageUri == null) {
            when (val res = JarvisCommandExecutor.execute(context, trimmed, torchOn, onTorchChanged)) {
                is JarvisCommandResult.Executed -> {
                    onSystemNotice("${res.badge}: ${res.speakText.ifBlank { res.message }}")
                    if (autoSpeakEnabled && res.speakText.isNotBlank()) {
                        speaker.speakText("cmd_${System.currentTimeMillis()}", res.speakText)
                    }
                    return
                }
                is JarvisCommandResult.TriggerBriefing -> {
                    onSendPrompt(res.prompt)
                    return
                }
                is JarvisCommandResult.ForwardToAi -> {
                    onSendPrompt(res.prompt)
                    return
                }
            }
        }
        onSendPrompt(raw)
    }
    val sphereState = when {
        generationState.errorMessage != null -> SphereActivityState.ERROR
        generationState.streamingText.isNotEmpty() || speakingId != null -> SphereActivityState.STREAMING
        generationState.isThinking -> SphereActivityState.THINKING
        else -> SphereActivityState.IDLE
    }

    val matchingSlashCommands = remember(composerText) {
        if (composerText.startsWith("/") && !composerText.contains(" ")) {
            SLASH_COMMANDS.filter { it.command.startsWith(composerText.lowercase()) }
        } else {
            emptyList()
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onAttachImage(uri)
        }
    }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull().orEmpty()
            if (spoken.isNotBlank()) {
                composerText = if (composerText.isBlank()) spoken else "$composerText $spoken"
            }
        }
    }

    LaunchedEffect(
        messages.size,
        generationState.streamingText.length,
        generationState.isThinking,
        followUpSuggestions.size
    ) {
        val total = messages.size +
            (if (generationState.isThinking || generationState.streamingText.isNotEmpty()) 2 else 0) +
            (if (followUpSuggestions.isNotEmpty()) 1 else 0)
        if (total > 0) {
            listState.animateScrollToItem((total - 1).coerceAtLeast(0))
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Clean Liquid Glass Top Header with Attached Emblem Logo (Add button removed per request)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HolographicOrbBadge(size = 44.dp, glowing = isGenerating || speakingId != null)
                Column {
                    Text(
                        text = stringResource(id = R.string.app_name),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = HoloIce,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${preferences.modeEnum.displayName} · ${preferences.personaEnum.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = HoloCyan
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // Auto-speak J.A.R.V.I.S. voice toggle
                IconButton(
                    onClick = {
                        if (autoSpeakEnabled && speakingId != null) {
                            speaker.stop()
                        }
                        onToggleAutoSpeak()
                    },
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (autoSpeakEnabled) HoloMint.copy(alpha = 0.22f) else Color(0x1CFFFFFF)
                        )
                        .border(
                            1.dp,
                            if (autoSpeakEnabled) HoloMint.copy(alpha = 0.55f) else GlassStrokeSubtle,
                            CircleShape
                        )
                        .testTag("chat_auto_speak_button")
                ) {
                    Icon(
                        imageVector = if (autoSpeakEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                        contentDescription = stringResource(id = R.string.cd_auto_speak),
                        tint = if (autoSpeakEnabled) HoloMint else InkMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Export full conversation transcript when messages exist
                if (messages.isNotEmpty()) {
                    IconButton(
                        onClick = {
                            val transcript = buildString {
                                appendLine("# Manan Saini AI — Conversation")
                                appendLine()
                                messages.forEach { m ->
                                    appendLine(if (m.isUser) "**You:**" else "**Manan Saini:**")
                                    appendLine(m.text)
                                    appendLine()
                                }
                            }
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, transcript)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Export conversation"))
                        },
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0x1CFFFFFF))
                            .border(1.dp, GlassStrokeSubtle, CircleShape)
                            .testTag("export_chat_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.IosShare,
                            contentDescription = "Export conversation",
                            tint = HoloIce,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // Model mode selector pill bar
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(bottom = 8.dp)
        ) {
            items(AiMode.entries) { mode ->
                val selected = preferences.modeEnum == mode
                LiquidGlassSurface(
                    onClick = { onSelectMode(mode) },
                    tilt = tilt,
                    lightingIntensity = if (selected) lighting else lighting * 0.6f,
                    accentColor = if (mode == AiMode.DEEP_THINK) HoloViolet else HoloCyan,
                    elevated = selected,
                    shape = RoundedCornerShape(24.dp),
                    contentPadding = 0.dp,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("mode_chip_${mode.wireValue.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = mode.displayName,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) HoloIce else InkSecondary
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (selected) {
                                        (if (mode == AiMode.DEEP_THINK) HoloViolet else HoloCyan).copy(alpha = 0.28f)
                                    } else {
                                        Color(0x16FFFFFF)
                                    }
                                )
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = mode.badge,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) HoloIce else InkMuted
                            )
                        }
                    }
                }
            }
        }

        // Main Chat Feed or Interactive Sphere Empty Stage
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (messages.isEmpty() && !isGenerating && generationState.errorMessage == null) {
                EmptyChatStage(
                    tilt = tilt,
                    lighting = lighting,
                    hapticsEnabled = preferences.hapticsEnabled,
                    onPickStarter = { body -> onSendPrompt(body) },
                    onPrefillPrompt = { template -> composerText = template },
                    onLaunchVision = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                )
            } else {
                val lastModelMsg = messages.lastOrNull { !it.isUser }
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(items = messages, key = { it.id.ifBlank { it.hashCode().toString() } }) { message ->
                        MessageBubble(
                            message = message,
                            tilt = tilt,
                            lighting = lighting,
                            isLastModelMessage = !message.isUser && message.id == lastModelMsg?.id,
                            isSpeaking = speakingId == message.id,
                            onToggleSpeak = { speaker.toggleSpeak(message.id, message.text) },
                            onRegenerate = onRegenerate,
                            onQuickRefine = { instruction -> onSendPrompt(instruction) }
                        )
                    }

                    if (isGenerating &&
                        generationState.optimisticUserPrompt != null &&
                        messages.none { it.isUser && it.text == generationState.optimisticUserPrompt }
                    ) {
                        item(key = "optimistic_user") {
                            UserBubble(
                                text = generationState.optimisticUserPrompt,
                                hasImage = false,
                                tilt = tilt,
                                lighting = lighting
                            )
                        }
                    }

                    if (generationState.isThinking) {
                        item(key = "thinking_bubble") {
                            ThinkingSphereBubble(
                                tilt = tilt,
                                lighting = lighting,
                                state = sphereState,
                                mode = preferences.modeEnum,
                                elapsedMs = generationElapsedMs
                            )
                        }
                    } else if (generationState.streamingText.isNotEmpty()) {
                        item(key = "streaming_bubble") {
                            AssistantBubble(
                                text = generationState.streamingText,
                                isStreaming = true,
                                showActions = false,
                                isSpeaking = false,
                                elapsedMs = generationElapsedMs,
                                tokensPerSec = estimatedTokensPerSec,
                                tilt = tilt,
                                lighting = lighting,
                                onToggleSpeak = {},
                                onRegenerate = {},
                                onQuickRefine = {}
                            )
                        }
                    }

                    // Smart AI Follow-Up Suggestion Chips
                    if (!isGenerating && followUpSuggestions.isNotEmpty()) {
                        item(key = "follow_up_chips") {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "SUGGESTED NEXT",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = HoloCyan
                                )
                                followUpSuggestions.forEach { chip ->
                                    LiquidGlassSurface(
                                        onClick = { onSendPrompt(chip) },
                                        tilt = tilt,
                                        lightingIntensity = lighting * 0.85f,
                                        accentColor = HoloCyan,
                                        shape = RoundedCornerShape(18.dp),
                                        contentPadding = 12.dp,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.AutoAwesome,
                                                contentDescription = null,
                                                tint = HoloCyan,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = chip,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = HoloIce,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (!generationState.errorMessage.isNullOrBlank()) {
                        item(key = "error_banner") {
                            LiquidGlassSurface(
                                tilt = tilt,
                                accentColor = ErrorCrimson,
                                shape = RoundedCornerShape(22.dp),
                                contentPadding = 14.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ErrorOutline,
                                        contentDescription = null,
                                        tint = ErrorCrimson,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Text(
                                        text = generationState.errorMessage,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = InkPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(onClick = onDismissError) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Dismiss error",
                                            tint = InkSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Slash Command Floating Liquid Glass Menu
        AnimatedVisibility(
            visible = matchingSlashCommands.isNotEmpty(),
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            LiquidGlassSurface(
                tilt = tilt,
                lightingIntensity = lighting,
                elevated = true,
                shape = RoundedCornerShape(22.dp),
                contentPadding = 8.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(matchingSlashCommands) { cmd ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(HoloCyan.copy(alpha = 0.16f))
                                .border(1.dp, GlassStrokeCyan, RoundedCornerShape(14.dp))
                                .clickable { composerText = cmd.prefix }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Terminal,
                                contentDescription = null,
                                tint = HoloCyan,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "${cmd.command} · ${cmd.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = HoloIce
                            )
                        }
                    }
                }
            }
        }

        // Attached Image Preview Chip
        AnimatedVisibility(
            visible = attachedImageUri != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, GlassStrokeCyan, RoundedCornerShape(16.dp))
                ) {
                    AsyncImage(
                        model = attachedImageUri,
                        contentDescription = "Attached image preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Image ready for vision analysis",
                    style = MaterialTheme.typography.bodySmall,
                    color = HoloIce,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onClearAttachment) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(id = R.string.cd_remove_image),
                        tint = InkSecondary
                    )
                }
            }
        }

        // Floating Liquid Glass Composer Bar
        LiquidGlassSurface(
            tilt = tilt,
            lightingIntensity = lighting,
            elevated = true,
            shape = RoundedCornerShape(30.dp),
            contentPadding = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp)
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.testTag("attach_image_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Image,
                        contentDescription = stringResource(id = R.string.cd_attach_image),
                        tint = InkSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 12.dp, horizontal = 4.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (composerText.isEmpty()) {
                        Text(
                            text = "Ask or type / for commands...",
                            style = MaterialTheme.typography.bodyLarge,
                            color = InkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = composerText,
                        onValueChange = { composerText = it },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = InkPrimary),
                        cursorBrush = SolidColor(HoloCyan),
                        maxLines = 5,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chat_prompt_input")
                    )
                }

                IconButton(
                    onClick = {
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(
                                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                            )
                            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to Manan Saini")
                        }
                        try {
                            speechLauncher.launch(intent)
                        } catch (_: ActivityNotFoundException) {
                            onVoiceUnavailable()
                        }
                    },
                    modifier = Modifier.testTag("voice_input_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Mic,
                        contentDescription = stringResource(id = R.string.cd_voice_input),
                        tint = InkSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                val canSend = composerText.isNotBlank() || attachedImageUri != null
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            if (isGenerating) {
                                Brush.linearGradient(listOf(ErrorCrimson, HoloViolet))
                            } else if (canSend) {
                                Brush.linearGradient(listOf(HoloCyan, HoloSapphire, HoloViolet))
                            } else {
                                Brush.linearGradient(listOf(Color(0x22FFFFFF), Color(0x16FFFFFF)))
                            }
                        )
                        .clickable(enabled = isGenerating || canSend) {
                            if (isGenerating) {
                                onStopGeneration()
                            } else {
                                val textToSend = composerText
                                composerText = ""
                                submitInput(textToSend)
                            }
                        }
                        .testTag(if (isGenerating) "stop_generation_button" else "send_message_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isGenerating) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.Send,
                        contentDescription = stringResource(
                            id = if (isGenerating) R.string.cd_stop_generation else R.string.cd_send_message
                        ),
                        tint = if (isGenerating || canSend) Color(0xFF041021) else InkMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

private data class QuickWorkTile(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val prompt: String? = null,
    val isVision: Boolean = false
)

private val QUICK_WORK_TILES = listOf(
    QuickWorkTile(
        title = "Code Builder",
        subtitle = "Ship apps & fixes",
        icon = Icons.Rounded.Code,
        accent = HoloCyan,
        prompt = "Write clean, production-ready code with clear architecture and edge-case handling for: "
    ),
    QuickWorkTile(
        title = "Deep Research",
        subtitle = "Analyze & verify",
        icon = Icons.Rounded.TravelExplore,
        accent = HoloViolet,
        prompt = "Run a deep structured breakdown with pros, cons, and key insights on: "
    ),
    QuickWorkTile(
        title = "Write & Polish",
        subtitle = "Emails & essays",
        icon = Icons.Rounded.EditNote,
        accent = HoloMint,
        prompt = "Draft a crisp, persuasive, executive-grade piece on: "
    ),
    QuickWorkTile(
        title = "Math & Logic",
        subtitle = "Step-by-step proofs",
        icon = Icons.Rounded.Calculate,
        accent = HoloSapphire,
        prompt = "Solve step-by-step and double-check every calculation for: "
    ),
    QuickWorkTile(
        title = "Image Vision",
        subtitle = "Analyze a photo",
        icon = Icons.Rounded.ImageSearch,
        accent = HoloCyan,
        isVision = true
    ),
    QuickWorkTile(
        title = "Strategy Plan",
        subtitle = "Roadmaps in seconds",
        icon = Icons.Rounded.Insights,
        accent = HoloViolet,
        prompt = "Create a high-impact 30-60-90 day execution plan with milestones for: "
    )
)

@Composable
private fun EmptyChatStage(
    tilt: MotionTilt,
    lighting: Float,
    hapticsEnabled: Boolean,
    onPickStarter: (String) -> Unit,
    onPrefillPrompt: (String) -> Unit,
    onLaunchVision: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                HolographicSphere(
                    tilt = tilt,
                    size = 208.dp,
                    activityState = SphereActivityState.IDLE,
                    lightingIntensity = lighting,
                    hapticsEnabled = hapticsEnabled
                )
                Text(
                    text = stringResource(id = R.string.empty_chat_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = HoloIce,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(id = R.string.empty_chat_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(10.dp))
            }
        }

        // 2x3 Instant Work Launcher Grid
        item {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "INSTANT WORK LAUNCHER",
                    style = MaterialTheme.typography.labelSmall,
                    color = HoloCyan
                )
                QUICK_WORK_TILES.chunked(2).forEach { rowItems ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        rowItems.forEach { tile ->
                            LiquidGlassSurface(
                                onClick = {
                                    if (tile.isVision) {
                                        onLaunchVision()
                                    } else {
                                        tile.prompt?.let(onPrefillPrompt)
                                    }
                                },
                                tilt = tilt,
                                lightingIntensity = lighting * 0.92f,
                                accentColor = tile.accent,
                                shape = RoundedCornerShape(22.dp),
                                contentPadding = 14.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("quick_work_${tile.title.lowercase().replace(" ", "_").replace("&", "and")}")
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(11.dp))
                                            .background(tile.accent.copy(alpha = 0.18f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = tile.icon,
                                            contentDescription = tile.title,
                                            tint = tile.accent,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                    Text(
                                        text = tile.title,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = HoloIce,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = tile.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = InkMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "POPULAR STARTERS",
                style = MaterialTheme.typography.labelSmall,
                color = InkMuted,
                modifier = Modifier.fillMaxWidth()
            )
        }

        items(CURATED_STARTER_PROMPTS.take(2)) { starter ->
            LiquidGlassSurface(
                onClick = { onPickStarter(starter.body) },
                tilt = tilt,
                lightingIntensity = lighting,
                enableTiltPerspective = true,
                shape = RoundedCornerShape(22.dp),
                contentPadding = 14.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(HoloCyan.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = HoloCyan,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = starter.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = InkPrimary
                        )
                        Text(
                            text = starter.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageBubble(
    message: ChatMessage,
    tilt: MotionTilt,
    lighting: Float,
    isLastModelMessage: Boolean,
    isSpeaking: Boolean,
    onToggleSpeak: () -> Unit,
    onRegenerate: () -> Unit,
    onQuickRefine: (String) -> Unit
) {
    if (message.isUser) {
        UserBubble(
            text = message.text,
            hasImage = message.hasImage,
            tilt = tilt,
            lighting = lighting
        )
    } else {
        AssistantBubble(
            text = message.text,
            isStreaming = false,
            showActions = isLastModelMessage,
            isSpeaking = isSpeaking,
            tilt = tilt,
            lighting = lighting,
            onToggleSpeak = onToggleSpeak,
            onRegenerate = onRegenerate,
            onQuickRefine = onQuickRefine
        )
    }
}

@Composable
private fun UserBubble(
    text: String,
    hasImage: Boolean,
    tilt: MotionTilt,
    lighting: Float
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
        LiquidGlassSurface(
            tilt = tilt,
            lightingIntensity = lighting,
            accentColor = HoloViolet,
            elevated = true,
            shape = RoundedCornerShape(24.dp, 24.dp, 8.dp, 24.dp),
            contentPadding = 14.dp,
            modifier = Modifier.widthIn(max = 310.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (hasImage) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Image,
                            contentDescription = null,
                            tint = HoloCyan,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Image attached",
                            style = MaterialTheme.typography.labelSmall,
                            color = HoloCyan
                        )
                    }
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = InkPrimary
                )
            }
        }
    }
}

@Composable
private fun AssistantBubble(
    text: String,
    isStreaming: Boolean,
    showActions: Boolean,
    isSpeaking: Boolean,
    tilt: MotionTilt,
    lighting: Float,
    onToggleSpeak: () -> Unit,
    onRegenerate: () -> Unit,
    onQuickRefine: (String) -> Unit,
    elapsedMs: Long = 0L,
    tokensPerSec: Int = 0
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 6.dp)
        ) {
            HolographicOrbBadge(size = 26.dp, glowing = isStreaming || isSpeaking)
            Text(
                text = when {
                    isStreaming -> "Manan Saini · streaming"
                    isSpeaking -> "Manan Saini · speaking"
                    else -> "Manan Saini"
                },
                style = MaterialTheme.typography.labelMedium,
                color = if (isStreaming || isSpeaking) HoloMint else HoloCyan
            )
            if (isStreaming) {
                Spacer(modifier = Modifier.weight(1f))
                TelemetryHudPill(
                    text = String.format(Locale.US, "%.1fs · %d tok/s", elapsedMs / 1000f, tokensPerSec),
                    accent = HoloMint
                )
            }
        }

        LiquidGlassSurface(
            tilt = tilt,
            lightingIntensity = lighting,
            accentColor = if (isStreaming || isSpeaking) HoloMint else HoloCyan,
            shape = RoundedCornerShape(8.dp, 24.dp, 24.dp, 24.dp),
            contentPadding = 16.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            MarkdownText(markdown = text)
        }

        if (!isStreaming) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 2.dp)
            ) {
                IconButton(onClick = onToggleSpeak) {
                    Icon(
                        imageVector = if (isSpeaking) Icons.Rounded.StopCircle else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = if (isSpeaking) "Stop speaking" else "Read aloud",
                        tint = if (isSpeaking) HoloMint else InkMuted,
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(onClick = { clipboard.setText(AnnotatedString(text)) }) {
                    Icon(
                        imageVector = Icons.Outlined.ContentCopy,
                        contentDescription = stringResource(id = R.string.cd_copy_message),
                        tint = InkMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = {
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, text)
                        }
                        context.startActivity(Intent.createChooser(sendIntent, "Share response"))
                    }
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = stringResource(id = R.string.cd_share_message),
                        tint = InkMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
                if (showActions) {
                    IconButton(onClick = onRegenerate) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = stringResource(id = R.string.cd_regenerate),
                            tint = InkMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (showActions) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    val actions = listOf(
                        "Shorter" to "Condense your previous answer into crisp bullet points.",
                        "Go Deeper" to "Expand your previous answer with deeper technical detail and examples.",
                        "Simplify" to "Rewrite your previous answer in simple, everyday language."
                    )
                    items(actions) { (label, prompt) ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0x16FFFFFF))
                                .border(1.dp, GlassStrokeSubtle, RoundedCornerShape(14.dp))
                                .clickable { onQuickRefine(prompt) }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = InkSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThinkingSphereBubble(
    tilt: MotionTilt,
    lighting: Float,
    state: SphereActivityState,
    mode: AiMode,
    elapsedMs: Long
) {
    val accent = if (mode == AiMode.DEEP_THINK) HoloViolet else HoloCyan
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        HolographicSphere(
            tilt = tilt,
            size = 70.dp,
            activityState = state,
            lightingIntensity = lighting
        )
        LiquidGlassSurface(
            tilt = tilt,
            lightingIntensity = lighting,
            accentColor = accent,
            shape = RoundedCornerShape(22.dp),
            contentPadding = 14.dp,
            modifier = Modifier.weight(1f)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = when (mode) {
                        AiMode.DEEP_THINK -> "Deep reasoning at Apex Max..."
                        AiMode.FLASH -> "Drafting instantly..."
                        AiMode.ULTIMATE -> "Synthesizing intelligence..."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = HoloIce
                )
                TelemetryHudPill(
                    text = String.format(Locale.US, "LIVE · %.1fs", elapsedMs / 1000f),
                    accent = accent
                )
            }
        }
    }
}

@Composable
private fun TelemetryHudPill(text: String, accent: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(accent.copy(alpha = 0.16f))
            .border(1.dp, accent.copy(alpha = 0.42f), RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Bolt,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(12.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = accent
        )
    }
}
