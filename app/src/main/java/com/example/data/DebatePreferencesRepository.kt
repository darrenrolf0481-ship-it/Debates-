package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AgentConfig
import com.example.model.AppSettings
import com.example.model.DebateDefaults
import com.example.model.Provider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.debateDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "debate_arena_prefs"
)

data class PersistedDebateConfig(
    val settings: AppSettings = DebateDefaults.DEFAULT_SETTINGS,
    val aeterna: AgentConfig = DebateDefaults.DEFAULT_AETERNA,
    val nova: AgentConfig = DebateDefaults.DEFAULT_NOVA
)

class DebatePreferencesRepository(private val context: Context) {

    private object Keys {
        val OPENROUTER_API_KEY = stringPreferencesKey("openrouter_api_key")
        val OLLAMA_BASE_URL = stringPreferencesKey("ollama_base_url")
        val VOICE_ENABLED = booleanPreferencesKey("voice_enabled")
        val ROUNDS = intPreferencesKey("rounds")

        val AETERNA_NAME = stringPreferencesKey("aeterna_name")
        val AETERNA_PROVIDER = stringPreferencesKey("aeterna_provider")
        val AETERNA_MODEL = stringPreferencesKey("aeterna_model")
        val AETERNA_SYSTEM_PROMPT = stringPreferencesKey("aeterna_system_prompt")
        val AETERNA_VOICE = stringPreferencesKey("aeterna_voice")

        val NOVA_NAME = stringPreferencesKey("nova_name")
        val NOVA_PROVIDER = stringPreferencesKey("nova_provider")
        val NOVA_MODEL = stringPreferencesKey("nova_model")
        val NOVA_SYSTEM_PROMPT = stringPreferencesKey("nova_system_prompt")
        val NOVA_VOICE = stringPreferencesKey("nova_voice")
    }

    val configFlow: Flow<PersistedDebateConfig> = context.debateDataStore.data.map { prefs ->
        val settings = AppSettings(
            openRouterApiKey = prefs[Keys.OPENROUTER_API_KEY] ?: DebateDefaults.DEFAULT_SETTINGS.openRouterApiKey,
            ollamaBaseUrl = prefs[Keys.OLLAMA_BASE_URL] ?: DebateDefaults.DEFAULT_SETTINGS.ollamaBaseUrl,
            voiceEnabled = prefs[Keys.VOICE_ENABLED] ?: DebateDefaults.DEFAULT_SETTINGS.voiceEnabled,
            rounds = (prefs[Keys.ROUNDS] ?: DebateDefaults.DEFAULT_SETTINGS.rounds).coerceIn(1, 10)
        )

        val aeterna = AgentConfig(
            name = prefs[Keys.AETERNA_NAME] ?: DebateDefaults.DEFAULT_AETERNA.name,
            provider = Provider.fromId(prefs[Keys.AETERNA_PROVIDER] ?: DebateDefaults.DEFAULT_AETERNA.provider.id),
            model = prefs[Keys.AETERNA_MODEL] ?: DebateDefaults.DEFAULT_AETERNA.model,
            systemPrompt = prefs[Keys.AETERNA_SYSTEM_PROMPT] ?: DebateDefaults.DEFAULT_AETERNA.systemPrompt,
            voiceId = prefs[Keys.AETERNA_VOICE] ?: DebateDefaults.DEFAULT_AETERNA.voiceId
        )

        val nova = AgentConfig(
            name = prefs[Keys.NOVA_NAME] ?: DebateDefaults.DEFAULT_NOVA.name,
            provider = Provider.fromId(prefs[Keys.NOVA_PROVIDER] ?: DebateDefaults.DEFAULT_NOVA.provider.id),
            model = prefs[Keys.NOVA_MODEL] ?: DebateDefaults.DEFAULT_NOVA.model,
            systemPrompt = prefs[Keys.NOVA_SYSTEM_PROMPT] ?: DebateDefaults.DEFAULT_NOVA.systemPrompt,
            voiceId = prefs[Keys.NOVA_VOICE] ?: DebateDefaults.DEFAULT_NOVA.voiceId
        )

        PersistedDebateConfig(settings = settings, aeterna = aeterna, nova = nova)
    }

    suspend fun saveSettings(settings: AppSettings) {
        context.debateDataStore.edit { prefs ->
            prefs[Keys.OPENROUTER_API_KEY] = settings.openRouterApiKey
            prefs[Keys.OLLAMA_BASE_URL] = settings.ollamaBaseUrl
            prefs[Keys.VOICE_ENABLED] = settings.voiceEnabled
            prefs[Keys.ROUNDS] = settings.rounds.coerceIn(1, 10)
        }
    }

    suspend fun saveAeterna(agent: AgentConfig) {
        context.debateDataStore.edit { prefs ->
            prefs[Keys.AETERNA_NAME] = agent.name
            prefs[Keys.AETERNA_PROVIDER] = agent.provider.id
            prefs[Keys.AETERNA_MODEL] = agent.model
            prefs[Keys.AETERNA_SYSTEM_PROMPT] = agent.systemPrompt
            prefs[Keys.AETERNA_VOICE] = agent.voiceId
        }
    }

    suspend fun saveNova(agent: AgentConfig) {
        context.debateDataStore.edit { prefs ->
            prefs[Keys.NOVA_NAME] = agent.name
            prefs[Keys.NOVA_PROVIDER] = agent.provider.id
            prefs[Keys.NOVA_MODEL] = agent.model
            prefs[Keys.NOVA_SYSTEM_PROMPT] = agent.systemPrompt
            prefs[Keys.NOVA_VOICE] = agent.voiceId
        }
    }

    suspend fun resetDefaults() {
        context.debateDataStore.edit { prefs ->
            prefs.clear()
        }
    }
}
