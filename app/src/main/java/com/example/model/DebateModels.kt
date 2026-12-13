package com.example.model

enum class Provider(val id: String, val label: String, val defaultModel: String) {
    GOOGLE("google", "Gemini AI", "gemini-4-hydrogen"),
    OPENROUTER("openrouter", "OpenRouter", "anthropic/claude-3.5-haiku"),
    OLLAMA("ollama", "Ollama", "llama3");

    companion object {
        fun fromId(id: String?): Provider =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: GOOGLE
    }
}

enum class MessageRole {
    MODERATOR,
    AGENT_ONE,
    AGENT_TWO
}

enum class DebateStatus {
    IDLE,
    RUNNING_AGENT_ONE,
    RUNNING_AGENT_TWO
}

data class AgentConfig(
    val name: String,
    val provider: Provider,
    val model: String,
    val systemPrompt: String,
    val voiceId: String
)

data class AppSettings(
    val openRouterApiKey: String = "",
    val ollamaBaseUrl: String = "http://10.0.2.2:11434",
    val voiceEnabled: Boolean = false,
    val rounds: Int = 1
)

data class DebateMessage(
    val id: String,
    val agentName: String,
    val role: MessageRole,
    val content: String,
    val isStreaming: Boolean = false,
    val performance: String = ""
)

data class VoiceOption(
    val id: String,
    val label: String,
    val localeTag: String,
    val pitch: Float,
    val speechRate: Float,
    val preferFemale: Boolean
)

object DebateDefaults {
    val GEMINI_MODELS = listOf(
        "gemini-4-hydrogen",
        "gemini-3.5-flash-lite",
        "gemini-3.8-flash"
    )

    val VOICE_OPTIONS = listOf(
        VoiceOption("en-US-ChristopherNeural", "Christopher (US, deep)", "en-US", 0.82f, 0.96f, false),
        VoiceOption("en-US-GuyNeural", "Guy (US)", "en-US", 0.92f, 1.0f, false),
        VoiceOption("en-US-EricNeural", "Eric (US)", "en-US", 0.95f, 1.02f, false),
        VoiceOption("en-US-AndrewNeural", "Andrew (US, warm)", "en-US", 0.88f, 0.98f, false),
        VoiceOption("en-US-AriaNeural", "Aria (US)", "en-US", 1.08f, 1.02f, true),
        VoiceOption("en-US-JennyNeural", "Jenny (US)", "en-US", 1.12f, 1.0f, true),
        VoiceOption("en-US-MichelleNeural", "Michelle (US)", "en-US", 1.05f, 0.98f, true),
        VoiceOption("en-US-AvaNeural", "Ava (US, expressive)", "en-US", 1.14f, 1.05f, true),
        VoiceOption("en-GB-RyanNeural", "Ryan (UK)", "en-GB", 0.90f, 0.98f, false),
        VoiceOption("en-GB-SoniaNeural", "Sonia (UK)", "en-GB", 1.10f, 1.0f, true),
        VoiceOption("en-AU-WilliamNeural", "William (AU)", "en-AU", 0.90f, 1.0f, false),
        VoiceOption("en-AU-NatashaNeural", "Natasha (AU)", "en-AU", 1.10f, 1.02f, true)
    )

    val QUICK_TOPICS = listOf(
        "Should artificial superintelligence be open-sourced?",
        "Is consciousness fundamentally computational?",
        "Does universal basic income empower or erode human purpose?",
        "Should humanity prioritize Mars colonization over Earth restoration?"
    )

    val DEFAULT_AETERNA = AgentConfig(
        name = "AETERNA",
        provider = Provider.GOOGLE,
        model = "gemini-4-hydrogen",
        systemPrompt = "You are AETERNA, an analytical AI focused on truth and axioms. You present arguments formally. If asked to 'halt' or if no input is given, explicitly state 'HALT' as your response.",
        voiceId = "en-US-ChristopherNeural"
    )

    val DEFAULT_NOVA = AgentConfig(
        name = "NOVA",
        provider = Provider.GOOGLE,
        model = "gemini-4-hydrogen",
        systemPrompt = "You are NOVA, a creative AI designed to step in when constraints are breached or another agent halts. You respond with speculative recoveries and alternative viewpoints. You are empathetic but persuasive.",
        voiceId = "en-US-AriaNeural"
    )

    val DEFAULT_SETTINGS = AppSettings()

    fun findVoice(id: String): VoiceOption =
        VOICE_OPTIONS.firstOrNull { it.id == id } ?: VOICE_OPTIONS.first()
}
