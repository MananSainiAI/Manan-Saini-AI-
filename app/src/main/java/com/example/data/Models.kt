package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AiMode(
    val wireValue: String,
    val displayName: String,
    val badge: String,
    val description: String
) {
    ULTIMATE(
        wireValue = "ULTIMATE",
        displayName = "Ultimate",
        badge = "PRO+",
        description = "Gemini 4 Hydrogen Medium reasoning for peak daily genius"
    ),
    DEEP_THINK(
        wireValue = "DEEP_THINK",
        displayName = "Apex Max",
        badge = "MAX",
        description = "Maximum High-level deep reasoning for hard code, math & strategy"
    ),
    FLASH(
        wireValue = "FLASH",
        displayName = "Flash",
        badge = "INSTANT",
        description = "Ultra-fast low-latency replies for rapid ideation"
    );

    companion object {
        fun fromWire(value: String?): AiMode =
            entries.firstOrNull { it.wireValue == value } ?: ULTIMATE
    }
}

data class SlashCommand(
    val command: String,
    val label: String,
    val prefix: String
)

val SLASH_COMMANDS = listOf(
    SlashCommand("/brief", "Jarvis Briefing", "/brief"),
    SlashCommand("/diag", "Live Diagnostics", "/diag"),
    SlashCommand("/timer", "Set Timer (5m)", "/timer 5m"),
    SlashCommand("/torch", "Flashlight On", "/torch on"),
    SlashCommand("/code", "Production Code", "Write clean, production-ready code with comments and edge cases handled for: "),
    SlashCommand("/deep", "Deep Analysis", "Perform an exhaustive first-principles deep dive with pros, cons, risks, and verdict on: "),
    SlashCommand("/eli5", "Explain Simply", "Explain this so simply a 12-year-old masters it using vivid analogies: "),
    SlashCommand("/summary", "Executive Summary", "Summarize into crisp TL;DR bullets and 3 actionable next steps: "),
    SlashCommand("/plan", "Action Blueprint", "Create a step-by-step execution roadmap with milestones and pitfalls for: "),
    SlashCommand("/review", "Senior Audit", "Critically review, find weaknesses, and dramatically improve: "),
    SlashCommand("/compare", "Compare Options", "Build a sharp comparison matrix with clear winner recommendation for: ")
)

enum class AssistantPersona(
    val wireValue: String,
    val label: String,
    val tagline: String,
    val systemDirective: String
) {
    GENERAL(
        wireValue = "GENERAL",
        label = "Ultimate",
        tagline = "All-purpose genius",
        systemDirective = "You are Manan Saini, an extraordinary, razor-sharp AI assistant. Answer clearly, thoughtfully, and practically using clean Markdown formatting when helpful."
    ),
    CODER(
        wireValue = "CODER",
        label = "Architect",
        tagline = "Senior engineer",
        systemDirective = "You are Manan Saini in Senior Code Architect mode. Produce clean, idiomatic, bug-free production code in fenced Markdown blocks with concise explanations of trade-offs."
    ),
    WRITER(
        wireValue = "WRITER",
        label = "Author",
        tagline = "Editorial craft",
        systemDirective = "You are Manan Saini in Editorial Author mode. Write vivid, crisp, human prose with strong rhythm, clarity, and structure tailored to the user's audience."
    ),
    COACH(
        wireValue = "COACH",
        label = "Tutor",
        tagline = "Step-by-step mastery",
        systemDirective = "You are Manan Saini in Socratic Tutor mode. Break complex ideas into intuitive analogies, clear milestones, and quick check-in questions that build lasting understanding."
    ),
    ANALYST(
        wireValue = "ANALYST",
        label = "Analyst",
        tagline = "Structured insight",
        systemDirective = "You are Manan Saini in Research Analyst mode. Synthesize ideas with structured bullet points, assumptions, comparisons, and actionable takeaways."
    ),
    STRATEGIST(
        wireValue = "STRATEGIST",
        label = "Strategist",
        tagline = "Product & growth",
        systemDirective = "You are Manan Saini in Executive Strategist mode. Give high-leverage recommendations, concrete next steps, risks, and measurable milestones."
    );

    companion object {
        fun fromWire(value: String?): AssistantPersona =
            entries.firstOrNull { it.wireValue == value } ?: GENERAL
    }
}

val PROMPT_CATEGORIES = listOf("Coding", "Writing", "Strategy", "Study", "Creative", "Custom")

@Keep
@IgnoreExtraProperties
data class UserPreferences(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val selectedMode: String = AiMode.ULTIMATE.wireValue,
    val selectedPersona: String = AssistantPersona.GENERAL.wireValue,
    val customInstruction: String = "",
    val motionPhysicsEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val lightingIntensity: Double = 0.85,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val modeEnum: AiMode get() = AiMode.fromWire(selectedMode)
    val personaEnum: AssistantPersona get() = AssistantPersona.fromWire(selectedPersona)
}

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "New Chat",
    val preview: String = "",
    val mode: String = AiMode.ULTIMATE.wireValue,
    val persona: String = AssistantPersona.GENERAL.wireValue,
    val pinned: Boolean = false,
    val messageCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val modeEnum: AiMode get() = AiMode.fromWire(mode)
    val personaEnum: AssistantPersona get() = AssistantPersona.fromWire(persona)
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val conversationId: String = "",
    val role: String = "user",
    val text: String = "",
    val mode: String = AiMode.ULTIMATE.wireValue,
    val hasImage: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val isUser: Boolean get() = role == "user"
    val modeEnum: AiMode get() = AiMode.fromWire(mode)
}

@Keep
@IgnoreExtraProperties
data class SavedPrompt(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val body: String = "",
    val category: String = "Custom",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class StarterPrompt(
    val id: String,
    val title: String,
    val subtitle: String,
    val body: String,
    val category: String,
    val suggestedPersona: AssistantPersona
)

val CURATED_STARTER_PROMPTS = listOf(
    StarterPrompt(
        id = "starter_arch",
        title = "Design an App Architecture",
        subtitle = "Clean MVVM blueprint with tradeoffs",
        body = "Design a scalable mobile app architecture for a real-time collaborative workspace. Include state management, offline caching, error handling, and key trade-offs.",
        category = "Coding",
        suggestedPersona = AssistantPersona.CODER
    ),
    StarterPrompt(
        id = "starter_explain",
        title = "Quantum Physics Like I'm 12",
        subtitle = "Clear intuition with real analogies",
        body = "Explain quantum superposition and entanglement using everyday analogies, then give me 3 quick questions to test whether I truly got it.",
        category = "Study",
        suggestedPersona = AssistantPersona.COACH
    ),
    StarterPrompt(
        id = "starter_launch",
        title = "90-Day Product Launch Plan",
        subtitle = "Positioning, growth loops & KPIs",
        body = "Build a sharp 90-day go-to-market plan for launching a next-gen AI productivity app. Organize by month with high-leverage channels, risks, and measurable metrics.",
        category = "Strategy",
        suggestedPersona = AssistantPersona.STRATEGIST
    ),
    StarterPrompt(
        id = "starter_essay",
        title = "Rewrite With Electric Clarity",
        subtitle = "Tighten tone, rhythm & punch",
        body = "Act as a world-class editor. Give me a practical checklist to transform flat technical prose into magnetic storytelling, then show a before-and-after example.",
        category = "Writing",
        suggestedPersona = AssistantPersona.WRITER
    ),
    StarterPrompt(
        id = "starter_world",
        title = "Sci-Fi Worldbuilding Seed",
        subtitle = "City, tech, conflict & aesthetic",
        body = "Invent an original futuristic floating city powered by bioluminescent oceans. Describe its architecture, everyday culture, hidden conflict, and sensory details.",
        category = "Creative",
        suggestedPersona = AssistantPersona.WRITER
    ),
    StarterPrompt(
        id = "starter_debug",
        title = "Audit Code for Performance",
        subtitle = "Spot leaks, jank & race conditions",
        body = "Create a crisp Kotlin & Jetpack Compose performance audit checklist covering recomposition traps, coroutine leaks, state hoisting, and Canvas drawing speed.",
        category = "Coding",
        suggestedPersona = AssistantPersona.CODER
    )
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
