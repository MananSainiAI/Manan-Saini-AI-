package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOut
import com.example.core.configureAppCheck
import com.example.data.GeminiAiService
import com.example.data.MananRepository
import com.example.ui.AppTab
import com.example.ui.MananViewModel
import com.example.ui.components.LiquidFluidOverlay
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.MotionTilt
import com.example.ui.components.ObsidianAuroraBackground
import com.example.ui.components.rememberDeviceMotionTilt
import com.example.ui.components.rememberVoiceSpeaker
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.CoreScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.JarvisHudScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.HoloCyan
import com.example.ui.theme.HoloIce
import com.example.ui.theme.InkMuted
import com.example.ui.theme.MananSainiTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Initialize Firebase App Check with launch intent before any UI or ViewModels
        configureAppCheck(this, intent)

        // STEP 2: Full-bleed edge-to-edge rendering
        enableEdgeToEdge()

        setContent {
            MananSainiTheme {
                AppRoot()
            }
        }
    }
}

private fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

@Composable
private fun AppRoot(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(
        initialValue = auth.currentUser
    )
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = { })
    } else {
        key(user.uid) {
            AuthenticatedShell(user = user)
        }
    }
}

@Composable
private fun AuthenticatedShell(user: FirebaseUser) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val viewModel: MananViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                MananViewModel(
                    repository = MananRepository(db),
                    aiService = GeminiAiService(),
                    currentUserId = user.uid,
                    userDisplayName = user.displayName,
                    userEmail = user.email,
                    userPhotoUrl = user.photoUrl?.toString()
                )
            }
        }
    )

    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val conversationsState by viewModel.conversationsState.collectAsStateWithLifecycle()
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val savedPromptsState by viewModel.savedPromptsState.collectAsStateWithLifecycle()
    val activeConversationId by viewModel.activeConversationId.collectAsStateWithLifecycle()
    val generationState by viewModel.generationState.collectAsStateWithLifecycle()
    val attachedImageUri by viewModel.attachedImageUri.collectAsStateWithLifecycle()
    val followUpSuggestions by viewModel.followUpSuggestions.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
    val autoSpeakEnabled by viewModel.autoSpeakEnabled.collectAsStateWithLifecycle()
    val jarvisVoiceEnabled by viewModel.jarvisVoiceEnabled.collectAsStateWithLifecycle()
    val torchOn by viewModel.torchOn.collectAsStateWithLifecycle()
    val jarvisHudState by viewModel.jarvisHudState.collectAsStateWithLifecycle()

    val sharedSpeaker = rememberVoiceSpeaker()
    val tilt by rememberDeviceMotionTilt(enabled = preferences.motionPhysicsEnabled)
    val lighting = preferences.lightingIntensity.toFloat()

    LaunchedEffect(toastMessage) {
        val msg = toastMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearToast()
    }

    if (selectedTab != AppTab.CHAT) {
        BackHandler {
            viewModel.selectTab(AppTab.CHAT)
        }
    }

    ObsidianAuroraBackground(tilt = tilt, lightingIntensity = lighting) {
        LiquidFluidOverlay(
            tilt = tilt,
            lightingIntensity = lighting,
            enabled = preferences.motionPhysicsEnabled
        ) {
            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.navigationBarsPadding()
                    )
                }
            ) { innerPadding ->
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                val useRail = maxWidth >= 700.dp

                val screenContent: @Composable (Modifier) -> Unit = { mod ->
                    Crossfade(
                        targetState = selectedTab,
                        label = "tab_crossfade",
                        modifier = mod
                    ) { tab ->
                        when (tab) {
                            AppTab.CHAT -> ChatScreen(
                                messagesState = messagesState,
                                generationState = generationState,
                                preferences = preferences,
                                attachedImageUri = attachedImageUri,
                                followUpSuggestions = followUpSuggestions,
                                autoSpeakEnabled = autoSpeakEnabled,
                                jarvisVoiceEnabled = jarvisVoiceEnabled,
                                torchOn = torchOn,
                                sharedSpeaker = sharedSpeaker,
                                tilt = tilt,
                                onSendPrompt = { viewModel.sendPrompt(it) },
                                onStopGeneration = { viewModel.stopGeneration() },
                                onRegenerate = { viewModel.regenerateLastResponse() },
                                onSelectMode = { viewModel.updateMode(it) },
                                onAttachImage = { uri -> viewModel.attachImage(context, uri) },
                                onClearAttachment = { viewModel.clearAttachment() },
                                onDismissError = { viewModel.clearError() },
                                onToggleAutoSpeak = { viewModel.toggleAutoSpeak() },
                                onTorchChanged = { viewModel.setTorchState(it) },
                                onSystemNotice = { msg ->
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                },
                                onVoiceUnavailable = {
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Voice input is unavailable on this device.")
                                    }
                                }
                            )
                            AppTab.JARVIS -> JarvisHudScreen(
                                hudState = jarvisHudState,
                                preferences = preferences,
                                torchOn = torchOn,
                                autoSpeakEnabled = autoSpeakEnabled,
                                jarvisVoiceEnabled = jarvisVoiceEnabled,
                                speaker = sharedSpeaker,
                                tilt = tilt,
                                onTorchChanged = { viewModel.setTorchState(it) },
                                onToggleAutoSpeak = { viewModel.toggleAutoSpeak() },
                                onToggleJarvisVoice = { viewModel.toggleJarvisVoice() },
                                onLocalCommandResult = { cmd, badge, msg, speak ->
                                    viewModel.setJarvisLocalResult(cmd, badge, msg, speak)
                                },
                                onRunAiCommand = { cmd, prompt, badge ->
                                    viewModel.runJarvisAiPrompt(cmd, prompt, badge)
                                },
                                onStopTask = { viewModel.stopJarvisTask() },
                                onOpenInChat = { prompt ->
                                    viewModel.selectTab(AppTab.CHAT)
                                    viewModel.sendPrompt(prompt)
                                },
                                onVoiceUnavailable = {
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Voice input is unavailable on this device.")
                                    }
                                }
                            )
                            AppTab.STUDIO -> StudioScreen(
                                savedPromptsState = savedPromptsState,
                                tilt = tilt,
                                lightingIntensity = lighting,
                                onLaunchPrompt = { body, persona ->
                                    viewModel.launchStarterPrompt(body, persona)
                                },
                                onSavePrompt = { id, title, body, category ->
                                    viewModel.savePrompt(id, title, body, category)
                                },
                                onDeletePrompt = { viewModel.deletePrompt(it) }
                            )
                            AppTab.HISTORY -> HistoryScreen(
                                conversationsState = conversationsState,
                                activeConversationId = activeConversationId,
                                tilt = tilt,
                                lightingIntensity = lighting,
                                onOpenConversation = { viewModel.openConversation(it) },
                                onNewChat = { viewModel.startNewChat() },
                                onTogglePin = { viewModel.togglePinConversation(it) },
                                onRenameConversation = { id, title ->
                                    viewModel.renameConversation(id, title)
                                },
                                onDeleteConversation = { viewModel.deleteConversation(it) }
                            )
                            AppTab.CORE -> CoreScreen(
                                preferences = preferences,
                                userEmail = viewModel.userEmail,
                                userPhotoUrl = viewModel.userPhotoUrl,
                                tilt = tilt,
                                onSelectPersona = { viewModel.updatePersona(it) },
                                onSaveCustomInstruction = { viewModel.updateCustomInstruction(it) },
                                onToggleMotionPhysics = { viewModel.updateMotionPhysics(it) },
                                onToggleHaptics = { viewModel.updateHaptics(it) },
                                onChangeLightingIntensity = { viewModel.updateLightingIntensity(it) },
                                onSignOut = {
                                    viewModel.stopGeneration()
                                    signOut(credentialManager, scope)
                                }
                            )
                        }
                    }
                }

                if (useRail) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        LiquidGlassNavRail(
                            selectedTab = selectedTab,
                            tilt = tilt,
                            lighting = lighting,
                            onSelectTab = { viewModel.selectTab(it) }
                        )
                        screenContent(Modifier.weight(1f).fillMaxHeight())
                    }
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        screenContent(Modifier.weight(1f).fillMaxWidth())
                        LiquidGlassBottomBar(
                            selectedTab = selectedTab,
                            tilt = tilt,
                            lighting = lighting,
                            onSelectTab = { viewModel.selectTab(it) }
                        )
                    }
                }
            }
            }
        }
    }
}

private data class NavDestination(
    val tab: AppTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val NAV_DESTINATIONS = listOf(
    NavDestination(
        tab = AppTab.CHAT,
        labelRes = R.string.nav_chat,
        selectedIcon = Icons.Rounded.ChatBubble,
        unselectedIcon = Icons.Outlined.ChatBubbleOutline,
        testTag = "nav_chat"
    ),
    NavDestination(
        tab = AppTab.JARVIS,
        labelRes = R.string.nav_jarvis,
        selectedIcon = Icons.Rounded.Radar,
        unselectedIcon = Icons.Outlined.Radar,
        testTag = "nav_jarvis"
    ),
    NavDestination(
        tab = AppTab.STUDIO,
        labelRes = R.string.nav_studio,
        selectedIcon = Icons.Rounded.AutoAwesome,
        unselectedIcon = Icons.Outlined.AutoAwesome,
        testTag = "nav_studio"
    ),
    NavDestination(
        tab = AppTab.HISTORY,
        labelRes = R.string.nav_history,
        selectedIcon = Icons.Rounded.History,
        unselectedIcon = Icons.Outlined.History,
        testTag = "nav_history"
    ),
    NavDestination(
        tab = AppTab.CORE,
        labelRes = R.string.nav_core,
        selectedIcon = Icons.Rounded.Tune,
        unselectedIcon = Icons.Outlined.Tune,
        testTag = "nav_core"
    )
)

@Composable
private fun LiquidGlassBottomBar(
    selectedTab: AppTab,
    tilt: MotionTilt,
    lighting: Float,
    onSelectTab: (AppTab) -> Unit
) {
    LiquidGlassSurface(
        tilt = tilt,
        lightingIntensity = lighting,
        elevated = true,
        shape = RoundedCornerShape(28.dp),
        contentPadding = 6.dp,
        interactiveRipple = false,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            NAV_DESTINATIONS.forEach { dest ->
                val selected = selectedTab == dest.tab
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            if (selected) HoloCyan.copy(alpha = 0.20f) else Color.Transparent
                        )
                        .clickable { onSelectTab(dest.tab) }
                        .testTag(dest.testTag),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                            contentDescription = stringResource(id = dest.labelRes),
                            tint = if (selected) HoloCyan else InkMuted,
                            modifier = Modifier.size(21.dp)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(id = dest.labelRes),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) HoloIce else InkMuted,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiquidGlassNavRail(
    selectedTab: AppTab,
    tilt: MotionTilt,
    lighting: Float,
    onSelectTab: (AppTab) -> Unit
) {
    LiquidGlassSurface(
        tilt = tilt,
        lightingIntensity = lighting,
        elevated = true,
        shape = RoundedCornerShape(28.dp),
        contentPadding = 8.dp,
        interactiveRipple = false,
        modifier = Modifier
            .fillMaxHeight()
            .width(86.dp)
            .padding(start = 12.dp, top = 12.dp, bottom = 12.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            NAV_DESTINATIONS.forEach { dest ->
                val selected = selectedTab == dest.tab
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            if (selected) HoloCyan.copy(alpha = 0.22f) else Color.Transparent
                        )
                        .clickable { onSelectTab(dest.tab) }
                        .testTag(dest.testTag),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                            contentDescription = stringResource(id = dest.labelRes),
                            tint = if (selected) HoloCyan else InkMuted,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(id = dest.labelRes),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) HoloIce else InkMuted
                        )
                    }
                }
            }
        }
    }
}
