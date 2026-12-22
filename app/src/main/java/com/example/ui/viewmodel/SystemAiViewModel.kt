package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AiMessageEntity
import com.example.data.model.PlayerProfileEntity
import com.example.data.model.QuestEntity
import com.example.data.repository.SystemAiRepository
import com.example.data.repository.SystemRepository
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "SystemAiViewModel"

sealed interface AiUiState {
    data object Idle : AiUiState
    data object Loading : AiUiState
    data class Streaming(val text: String) : AiUiState
    data class Error(val message: String) : AiUiState
}

class SystemAiViewModel(
    private val systemRepository: SystemRepository,
    private val aiRepository: SystemAiRepository = SystemAiRepository()
) : ViewModel() {

    val messages: StateFlow<List<AiMessageEntity>> = systemRepository.aiMessagesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _aiState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val aiState: StateFlow<AiUiState> = _aiState.asStateFlow()

    fun clearError() {
        if (_aiState.value is AiUiState.Error) {
            _aiState.value = AiUiState.Idle
        }
    }

    fun sendPrompt(
        prompt: String,
        player: PlayerProfileEntity?,
        quests: List<QuestEntity>
    ) {
        val clean = prompt.trim()
        if (clean.isEmpty() || player == null) return
        if (_aiState.value is AiUiState.Loading || _aiState.value is AiUiState.Streaming) return

        viewModelScope.launch {
            _aiState.value = AiUiState.Loading
            try {
                val recentHistory = messages.value.takeLast(8).map { msg ->
                    content(msg.role) { text(msg.content) }
                }
                systemRepository.saveAiMessage("user", clean)

                val ctx = aiRepository.buildPlayerContext(player, quests)
                val finalResponse = aiRepository.streamChatResponse(
                    userPrompt = clean,
                    playerContext = ctx,
                    history = recentHistory,
                    onChunk = { partial ->
                        _aiState.value = AiUiState.Streaming(partial)
                    }
                )

                if (finalResponse.isNotBlank()) {
                    systemRepository.saveAiMessage("model", finalResponse)
                    _aiState.value = AiUiState.Idle
                } else {
                    _aiState.value = AiUiState.Error("System AI returned an empty response. Please try again.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI chat timed out", e)
                _aiState.value = AiUiState.Error("Connection timed out. Check your network and try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI chat failed", e)
                val raw = e.localizedMessage.orEmpty()
                val friendly = when {
                    raw.contains("FirebaseApp is not initialized", ignoreCase = true) ->
                        "System AI isn't connected in this APK build yet (missing Firebase setup). All quests, timer, stats, themes, and avatar features work fully offline."
                    raw.contains("app check", ignoreCase = true) ->
                        "System AI is blocked by App Check verification in this standalone APK. Register the device App Check token in Firebase Console to enable AI chat."
                    else -> raw.ifBlank { "System AI could not connect. Verify internet connection." }
                }
                _aiState.value = AiUiState.Error(friendly)
            }
        }
    }

    fun generateQuests(
        player: PlayerProfileEntity?,
        quests: List<QuestEntity>,
        goalHint: String = "Analyze my stats, identify consistency weaknesses, and suggest 3 realistic personalized quests."
    ) {
        if (player == null) return
        if (_aiState.value is AiUiState.Loading || _aiState.value is AiUiState.Streaming) return

        viewModelScope.launch {
            _aiState.value = AiUiState.Loading
            try {
                systemRepository.saveAiMessage("user", "Generate 3 personalized quests for me: $goalHint")
                val result = aiRepository.generatePersonalizedQuests(player, quests, goalHint)
                systemRepository.saveAiMessage(
                    role = "model",
                    content = result.summary,
                    suggestedQuestsJson = result.rawQuestsJson
                )
                _aiState.value = AiUiState.Idle
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI quest generation timed out", e)
                _aiState.value = AiUiState.Error("Quest generation timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI quest generation failed", e)
                val raw = e.localizedMessage.orEmpty()
                val friendly = when {
                    raw.contains("FirebaseApp is not initialized", ignoreCase = true) ->
                        "System AI isn't connected in this APK build yet (missing Firebase setup). All other features work offline."
                    raw.contains("app check", ignoreCase = true) ->
                        "System AI is blocked by App Check verification in this standalone APK."
                    else -> raw.ifBlank { "Unable to generate AI quests right now." }
                }
                _aiState.value = AiUiState.Error(friendly)
            }
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            systemRepository.clearAiHistory()
            _aiState.value = AiUiState.Idle
        }
    }
}
