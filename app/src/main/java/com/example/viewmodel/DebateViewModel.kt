package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.DebateAiRepository
import com.example.data.DebateFirestoreRepository
import com.example.data.DebatePreferencesRepository
import com.example.data.LiveDebate
import com.example.data.VoteChoice
import com.example.model.AgentConfig
import com.example.model.AppSettings
import com.example.model.DebateDefaults
import com.example.model.DebateMessage
import com.example.model.DebateStatus
import com.example.model.MessageRole
import com.example.tts.DebateSpeechQueue
import com.example.tts.SpeechItem
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "DebateViewModel"

data class DebateUiState(
    val currentUserId: String = "",
    val settings: AppSettings = DebateDefaults.DEFAULT_SETTINGS,
    val aeterna: AgentConfig = DebateDefaults.DEFAULT_AETERNA,
    val nova: AgentConfig = DebateDefaults.DEFAULT_NOVA,
    val messages: List<DebateMessage> = emptyList(),
    val inputTopic: String = "",
    val status: DebateStatus = DebateStatus.IDLE,
    val errorMessage: String? = null,
    val speakingMessageId: String? = null,
    val publicDebates: List<LiveDebate> = emptyList(),
    val activeDebate: LiveDebate? = null,
    val userVote: VoteChoice? = null,
    val isVoting: Boolean = false
) {
    val isRunning: Boolean
        get() = status != DebateStatus.IDLE

    val canContinue: Boolean
        get() {
            if (status != DebateStatus.IDLE) return false
            val hasAgentTurn = messages.any { it.role != MessageRole.MODERATOR }
            val active = activeDebate
            val isOwnerOrLocal = active == null || active.ownerId == currentUserId
            return hasAgentTurn && isOwnerOrLocal
        }

    val canExportOrClear: Boolean
        get() = (messages.isNotEmpty() || activeDebate != null) && status == DebateStatus.IDLE
}

class DebateViewModel(
    private val currentUserId: String,
    private val prefsRepo: DebatePreferencesRepository,
    private val firestoreRepo: DebateFirestoreRepository,
    private val aiRepo: DebateAiRepository,
    private val speechQueue: DebateSpeechQueue
) : ViewModel() {

    private val _uiState = MutableStateFlow(DebateUiState(currentUserId = currentUserId))
    val uiState: StateFlow<DebateUiState> = _uiState.asStateFlow()

    private var activeDebateJob: Job? = null
    private var publicDebatesObserverJob: Job? = null
    private var activeDebateObserverJob: Job? = null
    private var userVoteObserverJob: Job? = null
    private var messagesObserverJob: Job? = null

    init {
        viewModelScope.launch {
            prefsRepo.configFlow.collect { persisted ->
                _uiState.update { state ->
                    state.copy(
                        settings = persisted.settings,
                        aeterna = persisted.aeterna,
                        nova = persisted.nova
                    )
                }
            }
        }

        viewModelScope.launch {
            speechQueue.speakingId.collect { id ->
                _uiState.update { it.copy(speakingMessageId = id) }
            }
        }

        if (currentUserId.isNotBlank()) {
            observePublicDebates()
        }
    }

    private fun observePublicDebates() {
        publicDebatesObserverJob?.cancel()
        publicDebatesObserverJob = viewModelScope.launch {
            firestoreRepo.observePublicDebates()
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    _uiState.update {
                        it.copy(errorMessage = rootError.message ?: "Failed to load live debates.")
                    }
                }
                .collect { debates ->
                    _uiState.update { it.copy(publicDebates = debates) }
                }
        }
    }

    private fun attachActiveDebateObservers(debateId: String, syncRemoteMessages: Boolean) {
        activeDebateObserverJob?.cancel()
        userVoteObserverJob?.cancel()
        messagesObserverJob?.cancel()

        activeDebateObserverJob = viewModelScope.launch {
            firestoreRepo.observeDebate(debateId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    _uiState.update {
                        it.copy(errorMessage = rootError.message ?: "Failed to observe live tally.")
                    }
                }
                .collect { debate ->
                    _uiState.update { it.copy(activeDebate = debate) }
                }
        }

        userVoteObserverJob = viewModelScope.launch {
            firestoreRepo.observeUserVote(debateId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    _uiState.update {
                        it.copy(errorMessage = rootError.message ?: "Failed to observe your vote.")
                    }
                }
                .collect { choice ->
                    _uiState.update { it.copy(userVote = choice) }
                }
        }

        if (syncRemoteMessages) {
            messagesObserverJob = viewModelScope.launch {
                firestoreRepo.observeDebateMessages(debateId)
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        _uiState.update {
                            it.copy(errorMessage = rootError.message ?: "Failed to load debate transcript.")
                        }
                    }
                    .collect { remoteMessages ->
                        _uiState.update { state ->
                            if (state.isRunning) state else state.copy(messages = remoteMessages)
                        }
                    }
            }
        }
    }

    fun selectLiveDebate(debateId: String) {
        if (_uiState.value.isRunning) return
        speechQueue.stop()
        val existing = _uiState.value.publicDebates.firstOrNull { it.id == debateId }
        _uiState.update {
            it.copy(
                activeDebate = existing,
                userVote = null,
                messages = emptyList(),
                errorMessage = null
            )
        }
        attachActiveDebateObservers(debateId = debateId, syncRemoteMessages = true)
    }

    fun castVote(choice: VoteChoice) {
        val debateId = _uiState.value.activeDebate?.id ?: return
        if (_uiState.value.isVoting) return

        viewModelScope.launch {
            _uiState.update { it.copy(isVoting = true, errorMessage = null) }
            val result = firestoreRepo.castOrToggleVote(debateId, choice)
            result.onFailure { err ->
                _uiState.update {
                    it.copy(errorMessage = err.localizedMessage ?: "Could not submit your vote.")
                }
            }
            _uiState.update { it.copy(isVoting = false) }
        }
    }

    fun closeActivePoll() {
        val debateId = _uiState.value.activeDebate?.id ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isVoting = true, errorMessage = null) }
            val result = firestoreRepo.closeVoting(debateId)
            result.onFailure { err ->
                _uiState.update {
                    it.copy(errorMessage = err.localizedMessage ?: "Could not close poll.")
                }
            }
            _uiState.update { it.copy(isVoting = false) }
        }
    }

    fun updateInputTopic(value: String) {
        _uiState.update { it.copy(inputTopic = value) }
    }

    fun updateSettings(updated: AppSettings) {
        _uiState.update { it.copy(settings = updated) }
        viewModelScope.launch {
            prefsRepo.saveSettings(updated)
        }
    }

    fun updateAeterna(updated: AgentConfig) {
        _uiState.update { it.copy(aeterna = updated) }
        viewModelScope.launch {
            prefsRepo.saveAeterna(updated)
        }
    }

    fun updateNova(updated: AgentConfig) {
        _uiState.update { it.copy(nova = updated) }
        viewModelScope.launch {
            prefsRepo.saveNova(updated)
        }
    }

    fun resetConfigurationDefaults() {
        speechQueue.stop()
        _uiState.update {
            it.copy(
                settings = DebateDefaults.DEFAULT_SETTINGS,
                aeterna = DebateDefaults.DEFAULT_AETERNA,
                nova = DebateDefaults.DEFAULT_NOVA
            )
        }
        viewModelScope.launch {
            prefsRepo.resetDefaults()
        }
    }

    fun toggleVoiceEnabled() {
        val current = _uiState.value.settings
        if (current.voiceEnabled) {
            speechQueue.stop()
        }
        updateSettings(current.copy(voiceEnabled = !current.voiceEnabled))
    }

    fun previewVoice(agent: AgentConfig) {
        speechQueue.speakNow(
            SpeechItem(
                id = "preview-${agent.name}",
                text = "Hello, I am ${agent.name}, ready for the debate.",
                voiceId = agent.voiceId
            )
        )
    }

    fun toggleSpeakMessage(message: DebateMessage) {
        if (_uiState.value.speakingMessageId == message.id) {
            speechQueue.stop()
        } else {
            val state = _uiState.value
            val voiceId = if (message.role == MessageRole.AGENT_TWO) {
                state.nova.voiceId
            } else {
                state.aeterna.voiceId
            }
            speechQueue.speakNow(
                SpeechItem(
                    id = message.id,
                    text = message.content,
                    voiceId = voiceId
                )
            )
        }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun clearDebate() {
        if (_uiState.value.isRunning) return
        speechQueue.stop()
        activeDebateObserverJob?.cancel()
        userVoteObserverJob?.cancel()
        messagesObserverJob?.cancel()
        _uiState.update {
            it.copy(
                activeDebate = null,
                userVote = null,
                messages = emptyList(),
                errorMessage = null
            )
        }
    }

    fun stopDebate() {
        activeDebateJob?.cancel()
        activeDebateJob = null
        _uiState.update { state ->
            state.copy(
                status = DebateStatus.IDLE,
                messages = state.messages.map { it.copy(isStreaming = false) }
            )
        }
    }

    fun startDebate(topicOverride: String? = null) {
        val state = _uiState.value
        val topic = (topicOverride ?: state.inputTopic).trim()
        if (topic.isEmpty() || state.isRunning) return

        speechQueue.stop()
        activeDebateObserverJob?.cancel()
        userVoteObserverJob?.cancel()
        messagesObserverJob?.cancel()

        val topicMessage = DebateMessage(
            id = "${System.currentTimeMillis()}-topic",
            agentName = "Moderator",
            role = MessageRole.MODERATOR,
            content = topic
        )

        _uiState.update {
            it.copy(
                activeDebate = null,
                userVote = null,
                messages = listOf(topicMessage),
                inputTopic = "",
                errorMessage = null
            )
        }

        launchDebateTurns(
            topic = topic,
            prior = emptyList(),
            startWithAgentOne = true,
            existingDebateId = null,
            startingTurnIndex = 1
        )
    }

    fun continueDebate() {
        val state = _uiState.value
        if (state.isRunning) return
        val lastTopicIndex = state.messages.indexOfLast { it.role == MessageRole.MODERATOR }
        if (lastTopicIndex == -1) return

        val topic = state.messages[lastTopicIndex].content
        val prior = state.messages.subList(lastTopicIndex + 1, state.messages.size)
        val lastRole = prior.lastOrNull()?.role
        val startWithAgentOne = lastRole != MessageRole.AGENT_ONE

        launchDebateTurns(
            topic = topic,
            prior = prior,
            startWithAgentOne = startWithAgentOne,
            existingDebateId = state.activeDebate?.id,
            startingTurnIndex = state.messages.size
        )
    }

    fun buildMarkdownTranscript(): String {
        val state = _uiState.value
        val sb = StringBuilder("# Synthetic Debate Transcript\n\n")
        state.activeDebate?.let { debate ->
            sb.append("**Live Score Tally:** ")
                .append(debate.agentOneName).append(" (").append(debate.agentOneVotes).append(") vs ")
                .append(debate.agentTwoName).append(" (").append(debate.agentTwoVotes).append(")\n\n")
        }
        state.messages.forEach { message ->
            sb.append("**").append(message.agentName).append("**:\n")
            sb.append(message.content).append("\n\n---\n\n")
        }
        return sb.toString()
    }

    fun detachListenersBeforeSignOut() {
        activeDebateJob?.cancel()
        publicDebatesObserverJob?.cancel()
        activeDebateObserverJob?.cancel()
        userVoteObserverJob?.cancel()
        messagesObserverJob?.cancel()
        speechQueue.stop()
    }

    private fun launchDebateTurns(
        topic: String,
        prior: List<DebateMessage>,
        startWithAgentOne: Boolean,
        existingDebateId: String?,
        startingTurnIndex: Int
    ) {
        activeDebateJob?.cancel()
        activeDebateJob = viewModelScope.launch {
            val snapshot = _uiState.value
            val rounds = snapshot.settings.rounds.coerceIn(1, 10)
            val aeterna = snapshot.aeterna
            val nova = snapshot.nova
            val transcript = prior.toMutableList()

            _uiState.update { it.copy(errorMessage = null) }

            var debateId = existingDebateId
            if (debateId == null) {
                val createdResult = firestoreRepo.createDebate(
                    topic = topic,
                    agentOneName = aeterna.name,
                    agentTwoName = nova.name
                )
                createdResult.onSuccess { newId ->
                    debateId = newId
                    attachActiveDebateObservers(debateId = newId, syncRemoteMessages = false)
                    firestoreRepo.appendMessage(
                        debateId = newId,
                        agentName = "Moderator",
                        role = MessageRole.MODERATOR,
                        content = topic,
                        turnIndex = 0
                    )
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(errorMessage = err.localizedMessage ?: "Could not create live voting room.")
                    }
                }
            }

            try {
                for (turn in 0 until rounds * 2) {
                    val isAgentOne = if (startWithAgentOne) turn % 2 == 0 else turn % 2 == 1
                    val agent = if (isAgentOne) aeterna else nova
                    val opponent = if (isAgentOne) nova else aeterna
                    val role = if (isAgentOne) MessageRole.AGENT_ONE else MessageRole.AGENT_TWO

                    _uiState.update {
                        it.copy(
                            status = if (isAgentOne) DebateStatus.RUNNING_AGENT_ONE else DebateStatus.RUNNING_AGENT_TWO
                        )
                    }

                    val last = transcript.lastOrNull()
                    val lastHalted = last != null && (
                        last.content.trim().isEmpty() ||
                            last.content.uppercase().contains("HALT")
                        )

                    val prompt = when {
                        transcript.isEmpty() ->
                            "The debate topic is: \"$topic\". Present your opening argument."

                        lastHalted ->
                            "The debate topic is: \"$topic\". The previous agent (${opponent.name}) halted or failed to respond. Recover the debate and provide your perspective."

                        else -> {
                            val history = transcript.joinToString("\n\n") { "${it.agentName}: ${it.content}" }
                            "The debate topic is: \"$topic\".\n\nTranscript so far:\n$history\n\nYou are ${agent.name}. Respond to ${opponent.name}'s latest points and advance your own position. Keep it focused."
                        }
                    }

                    val messageId = "${System.currentTimeMillis()}-$turn"
                    var insertedStreamingBubble = false

                    val finalText = aiRepo.generateResponse(
                        prompt = prompt,
                        agent = agent,
                        settings = _uiState.value.settings,
                        onStreamingChunk = { accumulated ->
                            if (accumulated.isNotEmpty()) {
                                val streamingMsg = DebateMessage(
                                    id = messageId,
                                    agentName = agent.name,
                                    role = role,
                                    content = accumulated,
                                    isStreaming = true
                                )
                                if (!insertedStreamingBubble) {
                                    insertedStreamingBubble = true
                                    _uiState.update { it.copy(messages = it.messages + streamingMsg) }
                                } else {
                                    _uiState.update { state ->
                                        state.copy(
                                            messages = state.messages.map { existing ->
                                                if (existing.id == messageId) streamingMsg else existing
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    )

                    val finalizedMsg = DebateMessage(
                        id = messageId,
                        agentName = agent.name,
                        role = role,
                        content = finalText,
                        isStreaming = false
                    )

                    transcript.add(finalizedMsg)
                    if (!insertedStreamingBubble) {
                        _uiState.update { it.copy(messages = it.messages + finalizedMsg) }
                    } else {
                        _uiState.update { state ->
                            state.copy(
                                messages = state.messages.map { existing ->
                                    if (existing.id == messageId) finalizedMsg else existing
                                }
                            )
                        }
                    }

                    val persistedDebateId = debateId
                    if (persistedDebateId != null && finalText.isNotBlank()) {
                        firestoreRepo.appendMessage(
                            debateId = persistedDebateId,
                            agentName = agent.name,
                            role = role,
                            content = finalText,
                            turnIndex = startingTurnIndex + turn
                        )
                    }

                    if (_uiState.value.settings.voiceEnabled && finalText.isNotBlank()) {
                        speechQueue.enqueue(
                            SpeechItem(
                                id = finalizedMsg.id,
                                text = finalText,
                                voiceId = agent.voiceId
                            )
                        )
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Debate turn timed out", e)
                _uiState.update {
                    it.copy(errorMessage = "Response timed out after failover attempt. Please try again.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Debate turn failed", e)
                _uiState.update {
                    it.copy(errorMessage = e.localizedMessage ?: "An unexpected error occurred during generation.")
                }
            } finally {
                activeDebateJob = null
                _uiState.update { state ->
                    state.copy(
                        status = DebateStatus.IDLE,
                        messages = state.messages.map { it.copy(isStreaming = false) }
                    )
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        detachListenersBeforeSignOut()
        speechQueue.shutdown()
    }
}
