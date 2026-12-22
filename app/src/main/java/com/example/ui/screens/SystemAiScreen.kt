package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddTask
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.AiMessageEntity
import com.example.data.model.PlayerProfileEntity
import com.example.data.model.QuestEntity
import com.example.data.model.SuggestedQuest
import com.example.data.repository.SystemAiRepository
import com.example.ui.components.HoloPanel
import com.example.ui.components.SystemHeaderTag
import com.example.ui.theme.SoloColors
import com.example.ui.viewmodel.AiUiState

@Composable
fun SystemAiScreen(
    player: PlayerProfileEntity?,
    quests: List<QuestEntity>,
    messages: List<AiMessageEntity>,
    aiState: AiUiState,
    onSendPrompt: (String) -> Unit,
    onGenerateQuests: () -> Unit,
    onAcceptQuest: (SuggestedQuest) -> Unit,
    onClearHistory: () -> Unit,
    onDismissError: () -> Unit
) {
    val palette = SoloColors
    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    // Derive accepted titles from actual Quest DB so switching tabs never loses state
    val existingQuestTitles = remember(quests) {
        quests.map { it.title.trim().lowercase() }.toSet()
    }

    val isLoading = aiState is AiUiState.Loading
    val isStreaming = aiState is AiUiState.Streaming
    val isBusy = isLoading || isStreaming

    // Scroll smoothly only on message count changes or loading/streaming state transitions (no chunk jitter)
    LaunchedEffect(messages.size, isLoading, isStreaming) {
        val totalItems = messages.size + if (isLoading || isStreaming) 1 else 0
        if (totalItems > 0) {
            listState.animateScrollToItem(totalItems - 1)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        SystemHeaderTag(
            label = "System AI",
            accentColor = palette.secondary,
            trailing = {
                IconButton(
                    onClick = onClearHistory,
                    modifier = Modifier.testTag("clear_ai_chat_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteSweep,
                        contentDescription = "Clear chat history",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        )

        Spacer(Modifier.height(6.dp))

        // Quick Action Chips
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            item {
                AssistChip(
                    onClick = { if (!isBusy) onGenerateQuests() },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(50),
                    label = { Text("Suggest Quests", style = MaterialTheme.typography.labelSmall) },
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = palette.primary
                        )
                    },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = palette.primarySoft,
                        labelColor = palette.primary
                    ),
                    border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.35f)),
                    modifier = Modifier.height(48.dp).testTag("ai_suggest_quests_chip")
                )
            }
            item {
                AiQuickChip(
                    label = "Analyze Progress",
                    enabled = !isBusy,
                    onClick = {
                        onSendPrompt("Analyze my current level, attributes, streak, and active quests. What is my #1 leverage point today?")
                    }
                )
            }
            item {
                AiQuickChip(
                    label = "Find Weaknesses",
                    enabled = !isBusy,
                    onClick = {
                        onSendPrompt("Identify weaknesses in my consistency and give me 3 practical, healthy fixes for this week.")
                    }
                )
            }
            item {
                AiQuickChip(
                    label = "Build Routine",
                    enabled = !isBusy,
                    onClick = {
                        onSendPrompt("Design a realistic 30-minute morning routine that boosts VIT, DISC, and FOC without burning out.")
                    }
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        // Error Banner
        if (aiState is AiUiState.Error) {
            HoloPanel(
                accentColor = palette.danger,
                contentPadding = 12.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = "AI Error",
                        tint = palette.danger,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = aiState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismissError) {
                        Text("×", style = MaterialTheme.typography.titleLarge, color = palette.danger)
                    }
                }
            }
        }

        // Chat Feed
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 8.dp)
        ) {
            if (messages.isEmpty() && !isBusy) {
                item {
                    HoloPanel(
                        accentColor = palette.secondary,
                        contentPadding = 20.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = "System AI Ready",
                                tint = palette.primary,
                                modifier = Modifier.size(34.dp)
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "System AI Ready",
                                style = MaterialTheme.typography.titleLarge,
                                color = palette.primary
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Connected to your live stats, quests, streak, and focus log. Ask for routine advice, weakness audits, or personalized daily quest drops.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary
                            )
                            Spacer(Modifier.height(14.dp))
                            Button(
                                onClick = onGenerateQuests,
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.primary,
                                    contentColor = palette.onPrimary
                                ),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("Generate 3 Quests", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }

            items(messages, key = { it.id }) { msg ->
                val isUser = msg.role == "user"
                val suggested = remember(msg.suggestedQuestsJson) {
                    SystemAiRepository.parseQuestsFromJson(msg.suggestedQuestsJson)
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
                ) {
                    Surface(
                        color = if (isUser) palette.primarySoft else palette.panelBg,
                        border = BorderStroke(
                            1.dp,
                            if (isUser) palette.primary.copy(alpha = 0.4f) else palette.borderSubtle
                        ),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth(if (isUser) 0.86f else 0.96f)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = if (isUser) "You" else "System AI",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isUser) palette.primary else palette.secondary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = msg.content,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textPrimary
                            )
                        }
                    }

                    if (suggested.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        suggested.forEach { sq ->
                            val alreadyAccepted = sq.title.trim().lowercase() in existingQuestTitles
                            HoloPanel(
                                accentColor = if (alreadyAccepted) palette.success else palette.primary,
                                contentPadding = 12.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp)
                            ) {
                                Column {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${sq.category.displayName.uppercase()} • ${sq.difficulty.displayName.uppercase()} • ${sq.attribute.code}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(sq.attribute.colorHex)
                                        )
                                        Text(
                                            text = "+${sq.expReward} EXP",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.primary
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = sq.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = palette.textPrimary
                                    )
                                    Text(
                                        text = sq.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.textSecondary
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Button(
                                        onClick = {
                                            if (!alreadyAccepted) onAcceptQuest(sq)
                                        },
                                        enabled = !alreadyAccepted,
                                        shape = RoundedCornerShape(50),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (alreadyAccepted) palette.success else palette.primary,
                                            contentColor = palette.onPrimary,
                                            disabledContainerColor = palette.success.copy(alpha = 0.2f),
                                            disabledContentColor = palette.success
                                        ),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AddTask,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = if (alreadyAccepted) "Added to Quest Log" else "Accept Quest",
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (isLoading) {
                item(key = "loading_indicator") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(vertical = 8.dp)
                    ) {
                        CircularProgressIndicator(
                            color = palette.primary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Analyzing your stats...",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.primary
                        )
                    }
                }
            }

            if (aiState is AiUiState.Streaming) {
                item(key = "streaming_bubble") {
                    Surface(
                        color = palette.panelBg,
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth(0.96f)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "System AI",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.primary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = aiState.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textPrimary
                            )
                        }
                    }
                }
            }
        }

        // Message Composer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = {
                    Text(
                        "Ask System AI...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textMuted
                    )
                },
                maxLines = 3,
                shape = RoundedCornerShape(24.dp),
                enabled = !isBusy && player != null,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.primary,
                    unfocusedBorderColor = palette.borderSubtle,
                    focusedTextColor = palette.textPrimary,
                    unfocusedTextColor = palette.textPrimary
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("ai_prompt_input")
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = {
                    val text = inputText.trim()
                    if (text.isNotEmpty()) {
                        onSendPrompt(text)
                        inputText = ""
                    }
                },
                enabled = inputText.isNotBlank() && !isBusy && player != null,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.primary,
                    contentColor = palette.onPrimary
                ),
                modifier = Modifier
                    .height(54.dp)
                    .testTag("ai_send_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "Send prompt to System AI"
                )
            }
        }
    }
}

@Composable
private fun AiQuickChip(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val palette = SoloColors
    AssistChip(
        onClick = { if (enabled) onClick() },
        enabled = enabled,
        shape = RoundedCornerShape(50),
        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
        colors = AssistChipDefaults.assistChipColors(
            containerColor = palette.chipUnselectedBg,
            labelColor = palette.textSecondary
        ),
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = Modifier.height(48.dp)
    )
}
