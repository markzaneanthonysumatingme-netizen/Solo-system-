package com.example.data.repository

import android.util.Log
import com.example.data.model.AttributeType
import com.example.data.model.PlayerProfileEntity
import com.example.data.model.ProgressionCalculator
import com.example.data.model.QuestCategory
import com.example.data.model.QuestDifficulty
import com.example.data.model.QuestEntity
import com.example.data.model.SuggestedQuest
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "SystemAiRepository"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

class SystemAiRepository {

    private val systemPrompt = """
        You are THE SYSTEM from a Solo Leveling-inspired real-life RPG self-improvement app called SOLO SYSTEM.
        Speak with crisp, encouraging, tactical authority using occasional subtle brackets like [ANALYSIS] or [RECOMMENDATION], while giving deeply practical, healthy, realistic advice.
        Never promote sleep deprivation, extreme overtraining, fasting, or harmful punishments.
        Always keep advice concrete, actionable today, and tailored to the player's actual stats, quests, streak, and focus minutes provided in context.
    """.trimIndent()

    private val questSuggestionsSchema = Schema.obj(
        properties = mapOf(
            "analysisSummary" to Schema.string(
                description = "Brief 2-3 sentence System analysis of player momentum, strengths, and consistency gaps."
            ),
            "quests" to Schema.array(
                description = "3 personalized, healthy, actionable quests tailored to the player.",
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(description = "Short punchy quest title (3-6 words)"),
                        "description" to Schema.string(description = "Clear concrete completion criteria"),
                        "category" to Schema.enumeration(
                            values = listOf("DAILY", "SIDE", "WEEKLY"),
                            description = "Quest category"
                        ),
                        "difficulty" to Schema.enumeration(
                            values = listOf("EASY", "NORMAL", "HARD", "EXTREME"),
                            description = "Appropriate difficulty"
                        ),
                        "attribute" to Schema.enumeration(
                            values = listOf("STR", "INT", "VIT", "DISC", "FOC", "CHA"),
                            description = "Primary attribute improved"
                        )
                    )
                )
            )
        )
    )

    private fun createChatModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content { text(systemPrompt) },
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private fun createQuestJsonModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content { text(systemPrompt) },
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = questSuggestionsSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryChatModel by lazy {
        createChatModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackChatModel by lazy {
        createChatModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    private val primaryQuestModel by lazy {
        createQuestJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackQuestModel by lazy {
        createQuestJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    fun buildPlayerContext(
        player: PlayerProfileEntity,
        quests: List<QuestEntity>
    ): String {
        val active = quests.filter { !it.isCompleted }
        val completed = quests.filter { it.isCompleted }
        val dailyActive = active.filter { it.categoryEnum == QuestCategory.DAILY }
        val weakestAttr = AttributeType.entries.minByOrNull { player.statValue(it) } ?: AttributeType.DISC
        val strongestAttr = AttributeType.entries.maxByOrNull { player.statValue(it) } ?: AttributeType.DISC

        return buildString {
            appendLine("=== LIVE PLAYER TELEMETRY ===")
            appendLine("Name: ${player.name} | Title: ${player.title}")
            appendLine("Rank: ${player.rank.displayName} | Level: ${player.level} | EXP: ${player.currentExp}/${ProgressionCalculator.expRequiredForLevel(player.level)}")
            appendLine("Streak: ${player.streakDays}d (Best: ${player.bestStreakDays}d) | Total Quests Done: ${player.totalQuestsCompleted}")
            appendLine("Total Focus Minutes: ${player.totalFocusMinutes}m | Daily Target: ${player.dailyFocusTargetMinutes}m")
            appendLine("Attributes -> STR:${player.str}, INT:${player.intStat}, VIT:${player.vit}, DISC:${player.disc}, FOC:${player.foc}, CHA:${player.cha}")
            appendLine("Strongest: ${strongestAttr.code} | Weakest: ${weakestAttr.code}")
            appendLine("Penalty Zone Active: ${player.penaltyActive}${if (player.penaltyActive) " (${player.penaltyReason})" else ""}")
            appendLine("Active Quests (${active.size}): ${active.take(6).joinToString("; ") { "${it.title} [${it.category}/${it.difficulty}/${it.primaryAttribute}]" }}")
            appendLine("Pending Dailies: ${dailyActive.size} | Completed Today/Total in Log: ${completed.size}")
        }
    }

    suspend fun streamChatResponse(
        userPrompt: String,
        playerContext: String,
        history: List<Content>,
        onChunk: (String) -> Unit
    ): String {
        val contextualPrompt = "$playerContext\n\nPLAYER QUERY: $userPrompt"
        return runWithFallback(primaryChatModel, fallbackChatModel) { model ->
            val chat = model.startChat(history = history)
            val buffer = StringBuilder()
            chat.sendMessageStream(contextualPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            buffer.toString()
        }
    }

    data class QuestProposalResult(
        val summary: String,
        val quests: List<SuggestedQuest>,
        val rawQuestsJson: String
    )

    suspend fun generatePersonalizedQuests(
        player: PlayerProfileEntity,
        quests: List<QuestEntity>,
        goalHint: String = "Balance my weakest attributes and improve daily consistency."
    ): QuestProposalResult {
        val contextBlock = buildPlayerContext(player, quests)
        val prompt = """
            $contextBlock

            TASK: Analyze the player's current stats and quests, then generate exactly 3 realistic, healthy, motivating personalized quests.
            Focus Goal: $goalHint
        """.trimIndent()

        val jsonText = runWithFallback(primaryQuestModel, fallbackQuestModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("System AI returned an empty response.")
        }

        val root = JSONObject(jsonText)
        val summary = root.optString("analysisSummary", "System scan complete. Here are your tailored quests.")
        val arr = root.getJSONArray("quests")
        val parsed = parseQuestsArray(arr)
        return QuestProposalResult(
            summary = summary,
            quests = parsed,
            rawQuestsJson = arr.toString()
        )
    }

    companion object {
        fun parseQuestsFromJson(json: String): List<SuggestedQuest> {
            if (json.isBlank()) return emptyList()
            return try {
                parseQuestsArray(JSONArray(json))
            } catch (_: Exception) {
                emptyList()
            }
        }

        private fun parseQuestsArray(arr: JSONArray): List<SuggestedQuest> {
            val out = mutableListOf<SuggestedQuest>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val cat = QuestCategory.fromName(obj.optString("category", "DAILY"))
                val diff = QuestDifficulty.fromName(obj.optString("difficulty", "NORMAL"))
                val attr = AttributeType.fromCode(obj.optString("attribute", "DISC"))
                out.add(
                    SuggestedQuest(
                        title = obj.optString("title", "System Challenge").trim(),
                        description = obj.optString("description", "Complete this personalized task.").trim(),
                        category = cat,
                        difficulty = diff,
                        attribute = attr,
                        expReward = ProgressionCalculator.calculateQuestExp(diff, cat),
                        statPointsReward = diff.statBonus
                    )
                )
            }
            return out
        }
    }
}
