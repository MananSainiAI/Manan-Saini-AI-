package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiMode
import com.example.data.AssistantPersona
import com.example.data.ChatMessage
import com.example.data.Conversation
import com.example.data.GeminiAiService
import com.example.data.MananRepository
import com.example.data.SavedPrompt
import com.example.data.UiState
import com.example.data.UserPreferences
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppTab {
    CHAT,
    JARVIS,
    STUDIO,
    HISTORY,
    CORE
}

data class ActiveGenerationState(
    val isThinking: Boolean = false,
    val streamingText: String = "",
    val optimisticUserPrompt: String? = null,
    val errorMessage: String? = null
)

data class JarvisHudState(
    val lastCommand: String = "",
    val statusBadge: String = "STANDBY",
    val responseText: String = "",
    val isProcessing: Boolean = false,
    val spokenSequenceId: Long = 0L,
    val lastSpokenText: String = "",
    val errorMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class MananViewModel(
    private val repository: MananRepository,
    private val aiService: GeminiAiService,
    val currentUserId: String,
    private val userDisplayName: String?,
    val userEmail: String?,
    val userPhotoUrl: String?
) : ViewModel() {

    private companion object {
        const val TAG = "MananViewModel"
        const val STOP_TIMEOUT_MS = 5000L
    }

    private val _selectedTab = MutableStateFlow(AppTab.CHAT)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    private val _generationState = MutableStateFlow(ActiveGenerationState())
    val generationState: StateFlow<ActiveGenerationState> = _generationState.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _attachedImageUri = MutableStateFlow<Uri?>(null)
    val attachedImageUri: StateFlow<Uri?> = _attachedImageUri.asStateFlow()

    private val _followUpSuggestions = MutableStateFlow<List<String>>(emptyList())
    val followUpSuggestions: StateFlow<List<String>> = _followUpSuggestions.asStateFlow()

    private val _attachedBitmap = MutableStateFlow<Bitmap?>(null)

    private val _autoSpeakEnabled = MutableStateFlow(true)
    val autoSpeakEnabled: StateFlow<Boolean> = _autoSpeakEnabled.asStateFlow()

    private val _jarvisVoiceEnabled = MutableStateFlow(true)
    val jarvisVoiceEnabled: StateFlow<Boolean> = _jarvisVoiceEnabled.asStateFlow()

    private val _torchOn = MutableStateFlow(false)
    val torchOn: StateFlow<Boolean> = _torchOn.asStateFlow()

    private val _jarvisHudState = MutableStateFlow(JarvisHudState())
    val jarvisHudState: StateFlow<JarvisHudState> = _jarvisHudState.asStateFlow()

    private var generationJob: Job? = null
    private var jarvisJob: Job? = null

    val preferences: StateFlow<UserPreferences> = repository.observePreferences(currentUserId)
        .map { it ?: UserPreferences(userId = currentUserId, displayName = userDisplayName.orEmpty()) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Failed observing preferences", firestoreError ?: error)
            emit(UserPreferences(userId = currentUserId, displayName = userDisplayName.orEmpty()))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UserPreferences(userId = currentUserId, displayName = userDisplayName.orEmpty())
        )

    val conversationsState: StateFlow<UiState<List<Conversation>>> =
        repository.observeConversations(currentUserId)
            .map<List<Conversation>, UiState<List<Conversation>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Error observing conversations", root)
                emit(UiState.Error(root.message ?: "Unable to load conversations"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val messagesState: StateFlow<UiState<List<ChatMessage>>> = _activeConversationId
        .flatMapLatest { convId ->
            if (convId.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeMessages(currentUserId, convId)
                    .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val root = firestoreError ?: error
                        Log.w(TAG, "Error observing messages", root)
                        emit(UiState.Error(root.message ?: "Unable to load messages"))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Success(emptyList())
        )

    val savedPromptsState: StateFlow<UiState<List<SavedPrompt>>> =
        repository.observeSavedPrompts(currentUserId)
            .map<List<SavedPrompt>, UiState<List<SavedPrompt>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Error observing saved prompts", root)
                emit(UiState.Error(root.message ?: "Unable to load saved prompts"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    init {
        viewModelScope.launch {
            repository.ensurePreferences(currentUserId, userDisplayName)
        }
    }

    fun selectTab(tab: AppTab) {
        _selectedTab.value = tab
    }

    fun startNewChat() {
        stopGeneration()
        _activeConversationId.value = null
        _followUpSuggestions.value = emptyList()
        _generationState.value = ActiveGenerationState()
        clearAttachment()
        _selectedTab.value = AppTab.CHAT
    }

    fun openConversation(conversationId: String) {
        stopGeneration()
        _activeConversationId.value = conversationId
        _followUpSuggestions.value = emptyList()
        _generationState.value = ActiveGenerationState()
        clearAttachment()
        _selectedTab.value = AppTab.CHAT
    }

    fun attachImage(context: Context, uri: Uri) {
        _attachedImageUri.value = uri
        viewModelScope.launch {
            val bitmap = aiService.loadScaledBitmap(context, uri)
            if (bitmap == null) {
                _attachedImageUri.value = null
                _toastMessage.value = "Could not load selected image."
            } else {
                _attachedBitmap.value = bitmap
            }
        }
    }

    fun clearAttachment() {
        _attachedImageUri.value = null
        _attachedBitmap.value = null
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun clearError() {
        _generationState.update { it.copy(errorMessage = null) }
    }

    fun stopGeneration() {
        generationJob?.cancel()
        generationJob = null
        _generationState.update {
            it.copy(isThinking = false, streamingText = "", optimisticUserPrompt = null)
        }
    }

    fun toggleAutoSpeak() {
        _autoSpeakEnabled.update { !it }
    }

    fun toggleJarvisVoice() {
        _jarvisVoiceEnabled.update { !it }
    }

    fun setTorchState(on: Boolean) {
        _torchOn.value = on
    }

    fun setJarvisLocalResult(command: String, badge: String, message: String, speakText: String = message) {
        jarvisJob?.cancel()
        jarvisJob = null
        _jarvisHudState.update { current ->
            current.copy(
                lastCommand = command,
                statusBadge = badge,
                responseText = message,
                isProcessing = false,
                errorMessage = null,
                spokenSequenceId = if (_autoSpeakEnabled.value && speakText.isNotBlank()) {
                    current.spokenSequenceId + 1L
                } else {
                    current.spokenSequenceId
                },
                lastSpokenText = if (_autoSpeakEnabled.value && speakText.isNotBlank()) speakText else current.lastSpokenText
            )
        }
    }

    fun stopJarvisTask() {
        jarvisJob?.cancel()
        jarvisJob = null
        _jarvisHudState.update { it.copy(isProcessing = false, statusBadge = "STANDBY") }
    }

    fun runJarvisAiPrompt(displayCommand: String, aiPrompt: String, statusBadge: String = "NEURAL SYNC") {
        jarvisJob?.cancel()
        _jarvisHudState.update {
            it.copy(
                lastCommand = displayCommand,
                statusBadge = statusBadge,
                responseText = "",
                isProcessing = true,
                errorMessage = null
            )
        }
        val mode = preferences.value.modeEnum
        val jarvisDirective = buildString {
            append("You are J.A.R.V.I.S., Manan Saini's ultra-intelligent, calm, articulate AI executive assistant. ")
            append("Respond with razor clarity, confidence, and conciseness (voice-friendly under 140 words unless the user asks for code or deep analysis). ")
            append("Address the user naturally without gimmicky roleplay clutter.")
            val custom = preferences.value.customInstruction
            if (custom.isNotBlank()) {
                append("\n\nUser preferences:\n")
                append(custom.trim())
            }
        }
        jarvisJob = viewModelScope.launch {
            try {
                val full = aiService.streamReply(
                    history = emptyList(),
                    userPrompt = aiPrompt,
                    imageBitmap = null,
                    mode = mode,
                    persona = AssistantPersona.GENERAL,
                    customInstruction = jarvisDirective,
                    onChunk = { partial ->
                        _jarvisHudState.update {
                            it.copy(
                                responseText = partial,
                                statusBadge = "TRANSMITTING",
                                isProcessing = true
                            )
                        }
                    }
                )
                if (full.isBlank()) {
                    _jarvisHudState.update {
                        it.copy(
                            isProcessing = false,
                            statusBadge = "ALERT",
                            errorMessage = "Empty neural response received. Please retry."
                        )
                    }
                    return@launch
                }
                _jarvisHudState.update { current ->
                    current.copy(
                        isProcessing = false,
                        statusBadge = "ONLINE · READY",
                        responseText = full,
                        errorMessage = null,
                        spokenSequenceId = if (_autoSpeakEnabled.value) current.spokenSequenceId + 1L else current.spokenSequenceId,
                        lastSpokenText = if (_autoSpeakEnabled.value) full else current.lastSpokenText
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Jarvis AI task failed", e)
                _jarvisHudState.update {
                    it.copy(
                        isProcessing = false,
                        statusBadge = "ALERT",
                        errorMessage = e.localizedMessage ?: "Neural uplink interrupted."
                    )
                }
            } finally {
                jarvisJob = null
            }
        }
    }

    fun sendPrompt(rawPrompt: String, overridePersona: AssistantPersona? = null) {
        val trimmed = rawPrompt.trim()
        val imageBitmap = _attachedBitmap.value
        if (trimmed.isEmpty() && imageBitmap == null) return
        if (_generationState.value.isThinking || _generationState.value.streamingText.isNotEmpty()) {
            return
        }

        val effectivePrompt = trimmed.ifEmpty { "Analyze this image in detail." }
        val prefs = preferences.value
        val mode = prefs.modeEnum
        val persona = overridePersona ?: prefs.personaEnum
        val customInstruction = prefs.customInstruction
        val existingHistory = (messagesState.value as? UiState.Success)?.data.orEmpty()
        val hasImage = imageBitmap != null

        clearAttachment()
        _followUpSuggestions.value = emptyList()
        _selectedTab.value = AppTab.CHAT
        _generationState.value = ActiveGenerationState(
            isThinking = true,
            streamingText = "",
            optimisticUserPrompt = effectivePrompt,
            errorMessage = null
        )

        val wasNewConversation = _activeConversationId.value == null

        generationJob = viewModelScope.launch {
            try {
                // Ensure conversation exists before appending messages (matches security rule exists())
                val convId = _activeConversationId.value ?: run {
                    val autoTitle = effectivePrompt
                        .replace('\n', ' ')
                        .trim()
                        .take(48)
                        .ifBlank { "Visual Analysis" }
                    val createResult = repository.createConversation(
                        userId = currentUserId,
                        title = autoTitle,
                        preview = effectivePrompt.take(200),
                        mode = mode,
                        persona = persona
                    )
                    val newId = createResult.getOrElse { err ->
                        _generationState.value = ActiveGenerationState(
                            errorMessage = err.localizedMessage ?: "Failed to create conversation."
                        )
                        return@launch
                    }
                    _activeConversationId.value = newId
                    newId
                }

                // Persist user turn
                repository.appendMessage(
                    userId = currentUserId,
                    conversationId = convId,
                    role = "user",
                    text = effectivePrompt,
                    mode = mode,
                    hasImage = hasImage
                ).onFailure {
                    _toastMessage.value = "Message sent, but cloud sync encountered an error."
                }

                // Stream reply from Firebase AI Logic
                val fullReply = aiService.streamReply(
                    history = existingHistory,
                    userPrompt = effectivePrompt,
                    imageBitmap = imageBitmap,
                    mode = mode,
                    persona = persona,
                    customInstruction = customInstruction,
                    onChunk = { partial ->
                        _generationState.update {
                            it.copy(isThinking = false, streamingText = partial)
                        }
                    }
                )

                if (fullReply.isBlank()) {
                    _generationState.value = ActiveGenerationState(
                        errorMessage = "The model returned an empty response. Please try again."
                    )
                    return@launch
                }

                repository.appendMessage(
                    userId = currentUserId,
                    conversationId = convId,
                    role = "model",
                    text = fullReply,
                    mode = mode,
                    hasImage = false
                ).onFailure {
                    _toastMessage.value = "Reply received, but failed to save to history."
                }

                _generationState.value = ActiveGenerationState()

                // Fire parallel lightweight AI enhancements (follow-up chips + smart chat title)
                launch {
                    val suggestions = aiService.generateFollowUps(effectivePrompt, fullReply)
                    if (_activeConversationId.value == convId && suggestions.isNotEmpty()) {
                        _followUpSuggestions.value = suggestions
                    }
                }
                if (wasNewConversation) {
                    launch {
                        val smartTitle = aiService.generateSmartTitle(effectivePrompt)
                        if (!smartTitle.isNullOrBlank()) {
                            repository.renameConversation(currentUserId, convId, smartTitle)
                        }
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI generation timed out", e)
                _generationState.value = ActiveGenerationState(
                    errorMessage = "Generation timed out. Please try Flash mode or retry."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI generation failed", e)
                _generationState.value = ActiveGenerationState(
                    errorMessage = e.localizedMessage ?: "Failed to reach AI service."
                )
            } finally {
                generationJob = null
            }
        }
    }

    fun regenerateLastResponse() {
        val currentMessages = (messagesState.value as? UiState.Success)?.data.orEmpty()
        val lastUserMsg = currentMessages.lastOrNull { it.isUser } ?: return
        sendPrompt(lastUserMsg.text)
    }

    fun launchStarterPrompt(body: String, persona: AssistantPersona) {
        startNewChat()
        sendPrompt(rawPrompt = body, overridePersona = persona)
    }

    fun updateMode(mode: AiMode) {
        viewModelScope.launch {
            repository.updatePreferences(userId = currentUserId, selectedMode = mode)
                .onFailure { _toastMessage.value = "Could not save model mode." }
        }
    }

    fun updatePersona(persona: AssistantPersona) {
        viewModelScope.launch {
            repository.updatePreferences(userId = currentUserId, selectedPersona = persona)
                .onFailure { _toastMessage.value = "Could not save assistant persona." }
        }
    }

    fun updateCustomInstruction(instruction: String) {
        viewModelScope.launch {
            repository.updatePreferences(
                userId = currentUserId,
                customInstruction = instruction
            ).onSuccess {
                _toastMessage.value = "Custom instructions saved."
            }.onFailure {
                _toastMessage.value = "Failed to save custom instructions."
            }
        }
    }

    fun updateMotionPhysics(enabled: Boolean) {
        viewModelScope.launch {
            repository.updatePreferences(userId = currentUserId, motionPhysicsEnabled = enabled)
        }
    }

    fun updateHaptics(enabled: Boolean) {
        viewModelScope.launch {
            repository.updatePreferences(userId = currentUserId, hapticsEnabled = enabled)
        }
    }

    fun updateLightingIntensity(intensity: Float) {
        viewModelScope.launch {
            repository.updatePreferences(
                userId = currentUserId,
                lightingIntensity = intensity.toDouble()
            )
        }
    }

    fun renameConversation(conversationId: String, newTitle: String) {
        viewModelScope.launch {
            repository.renameConversation(currentUserId, conversationId, newTitle)
                .onSuccess { _toastMessage.value = "Chat renamed." }
                .onFailure { _toastMessage.value = "Could not rename chat." }
        }
    }

    fun togglePinConversation(conversation: Conversation) {
        viewModelScope.launch {
            repository.togglePinConversation(currentUserId, conversation.id, !conversation.pinned)
                .onFailure { _toastMessage.value = "Could not update pin state." }
        }
    }

    fun deleteConversation(conversationId: String) {
        viewModelScope.launch {
            repository.deleteConversation(currentUserId, conversationId)
                .onSuccess {
                    if (_activeConversationId.value == conversationId) {
                        _activeConversationId.value = null
                    }
                    _toastMessage.value = "Chat deleted."
                }
                .onFailure { _toastMessage.value = "Could not delete chat." }
        }
    }

    fun savePrompt(promptId: String? = null, title: String, body: String, category: String) {
        viewModelScope.launch {
            repository.savePrompt(currentUserId, promptId, title, body, category)
                .onSuccess { _toastMessage.value = "Prompt saved to Studio." }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to save prompt." }
        }
    }

    fun deletePrompt(promptId: String) {
        viewModelScope.launch {
            repository.deletePrompt(currentUserId, promptId)
                .onSuccess { _toastMessage.value = "Prompt removed." }
                .onFailure { _toastMessage.value = "Could not delete prompt." }
        }
    }
}
