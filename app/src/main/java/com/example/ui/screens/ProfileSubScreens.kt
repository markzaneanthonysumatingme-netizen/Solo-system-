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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.RpgCatalogs
import com.example.data.model.AlarmEntity
import com.example.data.model.DungeonProgressEntity
import com.example.data.model.NotificationLogEntity
import com.example.data.model.PlayerProfileEntity
import com.example.data.model.SkillUnlockEntity
import com.example.ui.theme.SoloColors
import com.example.util.MusicMood
import com.example.util.SoundEffect
import com.example.util.SoundManager

@Composable
fun EvolutionSubScreen(player: PlayerProfileEntity, dungeons: List<DungeonProgressEntity>) {
    val palette = SoloColors
    val cleared = dungeons.sumOf { it.completedCount }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(RpgCatalogs.evolutionStages, key = { it.stage }) { st ->
            val unlocked = player.level >= st.minLevel && player.totalQuestsCompleted >= st.minQuests && cleared >= st.minDungeons
            val current = player.evolutionStage == st.stage
            Surface(
                color = palette.surface,
                border = BorderStroke(1.dp, if (current) palette.primary else palette.borderSubtle),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (unlocked) Icons.Rounded.CheckCircle else Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = if (unlocked) Color(st.colorHex) else palette.textMuted,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${st.stage}. ${st.name}" + if (current) " (Current)" else "", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = if (unlocked) palette.textPrimary else palette.textMuted)
                        Text(st.description, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                        Text("Req: Lv.${st.minLevel} · ${st.minQuests} quests · ${st.minDungeons} dungeons", style = MaterialTheme.typography.labelSmall, color = palette.primary)
                    }
                }
            }
        }
    }
}

@Composable
fun SkillTreeSubScreen(
    player: PlayerProfileEntity,
    unlockedSkills: List<SkillUnlockEntity>,
    onUpgradeSkill: (String) -> Unit
) {
    val palette = SoloColors
    var selectedCat by remember { mutableStateOf("Physical") }
    val levelMap = remember(unlockedSkills) { unlockedSkills.associate { it.skillId to it.level } }
    val filtered = remember(selectedCat) { RpgCatalogs.skills.filter { it.category == selectedCat } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("Available Stat / Skill Points: ${player.availableStatPoints}", style = MaterialTheme.typography.titleMedium, color = palette.primary)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Physical", "Intelligence", "Focus").forEach { c ->
                    FilterChip(selected = selectedCat == c, onClick = { selectedCat = c }, label = { Text(c) })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Discipline", "Social").forEach { c ->
                    FilterChip(selected = selectedCat == c, onClick = { selectedCat = c }, label = { Text(c) })
                }
            }
        }
        items(filtered, key = { it.id }) { sk ->
            val curLvl = levelMap[sk.id] ?: 0
            val canUpgrade = curLvl < sk.maxLevel && player.level >= sk.requiredLevel && player.availableStatPoints >= sk.pointCost
            Surface(
                color = palette.surface,
                border = BorderStroke(1.dp, if (curLvl > 0) palette.secondary.copy(alpha = 0.5f) else palette.borderSubtle),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${sk.name} (Lv.$curLvl/${sk.maxLevel})", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                        Text(sk.description, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                        Text("Req Lv.${sk.requiredLevel} · Cost ${sk.pointCost} pt", style = MaterialTheme.typography.labelSmall, color = palette.primary)
                    }
                    Button(
                        onClick = { onUpgradeSkill(sk.id) },
                        enabled = canUpgrade,
                        colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = Color.White),
                        modifier = Modifier.height(48.dp)
                    ) { Text(if (curLvl >= sk.maxLevel) "Max" else "Unlock") }
                }
            }
        }
    }
}

@Composable
fun AlarmsSubScreen(
    alarms: List<AlarmEntity>,
    onSaveAlarm: (AlarmEntity) -> Unit,
    onToggleAlarm: (AlarmEntity) -> Unit,
    onDeleteAlarm: (AlarmEntity) -> Unit
) {
    val palette = SoloColors
    var showAdd by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Alarms & Reminders", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                Button(
                    onClick = { showAdd = true },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = Color.White),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("Add")
                }
            }
            Text("Alarms include Snooze (5/10m) & Dismiss notification actions.", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
        }
        if (alarms.isEmpty()) {
            item {
                Surface(color = palette.surface, border = BorderStroke(1.dp, palette.borderSubtle), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Text("No custom alarms yet. Tap Add to schedule morning, training, study, or sleep alerts.", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary, modifier = Modifier.padding(16.dp))
                }
            }
        } else {
            items(alarms, key = { it.id }) { a ->
                Surface(color = palette.surface, border = BorderStroke(1.dp, palette.borderSubtle), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(String.format("%02d:%02d", a.hour, a.minute), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                            Text("${a.label} · ${a.category}", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                        }
                        Switch(checked = a.isEnabled, onCheckedChange = { onToggleAlarm(a) })
                        IconButton(onClick = { onDeleteAlarm(a) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = palette.danger, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var label by remember { mutableStateOf("Morning Protocol") }
        var cat by remember { mutableStateOf("Morning") }
        var hrText by remember { mutableStateOf("7") }
        var minText by remember { mutableStateOf("0") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            containerColor = palette.surface,
            title = { Text("New Alarm", color = palette.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = cat, onValueChange = { cat = it }, label = { Text("Category (Morning/Study/Training)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = hrText, onValueChange = { hrText = it.filter(Char::isDigit) }, label = { Text("Hour (0-23)") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = minText, onValueChange = { minText = it.filter(Char::isDigit) }, label = { Text("Min (0-59)") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSaveAlarm(
                        AlarmEntity(
                            label = label.ifBlank { "SYSTEM Alarm" },
                            category = cat.ifBlank { "General" },
                            hour = (hrText.toIntOrNull() ?: 7).coerceIn(0, 23),
                            minute = (minText.toIntOrNull() ?: 0).coerceIn(0, 59)
                        )
                    )
                    showAdd = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun AudioSettingsSubScreen(
    player: PlayerProfileEntity,
    onSaveAudio: (Boolean, Boolean, Float, Float, Float, Boolean, String) -> Unit
) {
    val palette = SoloColors
    var soundOn by remember(player.soundEnabled) { mutableStateOf(player.soundEnabled) }
    var musicOn by remember(player.musicEnabled) { mutableStateOf(player.musicEnabled) }
    var muted by remember(player.isMuted) { mutableStateOf(player.isMuted) }
    var master by remember(player.masterVolume) { mutableFloatStateOf(player.masterVolume) }
    var sfx by remember(player.sfxVolume) { mutableFloatStateOf(player.sfxVolume) }
    var musicVol by remember(player.musicVolume) { mutableFloatStateOf(player.musicVolume) }
    var mood by remember(player.musicMood) { mutableStateOf(player.musicMood) }

    fun push() = onSaveAudio(soundOn, musicOn, master, sfx, musicVol, muted, mood)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(color = palette.surface, border = BorderStroke(1.dp, palette.borderSubtle), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Procedural Offline Audio", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                    Text("SFX and ambient background drones are synthesized locally on-device with zero network usage.", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Sound Effects", color = palette.textPrimary)
                        Switch(checked = soundOn, onCheckedChange = { soundOn = it; push() })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Ambient Background Music", color = palette.textPrimary)
                        Switch(checked = musicOn, onCheckedChange = { musicOn = it; push() })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Mute All Audio", color = palette.textPrimary)
                        Switch(checked = muted, onCheckedChange = { muted = it; push() })
                    }

                    Text("Master Volume: ${(master * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                    Slider(value = master, onValueChange = { master = it }, onValueChangeFinished = { push() })

                    Text("SFX Volume: ${(sfx * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                    Slider(value = sfx, onValueChange = { sfx = it }, onValueChangeFinished = { push() })

                    Text("Music Volume: ${(musicVol * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                    Slider(value = musicVol, onValueChange = { musicVol = it }, onValueChangeFinished = { push() })

                    Text("Ambient Mood", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MusicMood.entries.take(2).forEach { m ->
                            FilterChip(selected = mood == m.name, onClick = { mood = m.name; push() }, label = { Text(m.label) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MusicMood.entries.drop(2).forEach { m ->
                            FilterChip(selected = mood == m.name, onClick = { mood = m.name; push() }, label = { Text(m.label) })
                        }
                    }

                    OutlinedButton(
                        onClick = { SoundManager.playSfx(SoundEffect.LEVEL_UP) },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Test Sound Effect")
                    }
                }
            }
        }
    }
}

@Composable
fun NotificationCenterSubScreen(
    logs: List<NotificationLogEntity>,
    onMarkAllRead: () -> Unit,
    onClearAll: () -> Unit
) {
    val palette = SoloColors
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Notification Center", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                Row {
                    TextButton(onClick = onMarkAllRead) { Text("Read All") }
                    TextButton(onClick = onClearAll) { Text("Clear", color = palette.danger) }
                }
            }
        }
        if (logs.isEmpty()) {
            item {
                Surface(color = palette.surface, border = BorderStroke(1.dp, palette.borderSubtle), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Text("No notifications recorded yet.", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary, modifier = Modifier.padding(16.dp))
                }
            }
        } else {
            items(logs, key = { it.id }) { n ->
                Surface(
                    color = palette.surface,
                    border = BorderStroke(1.dp, if (!n.isRead) palette.primary.copy(alpha = 0.5f) else palette.borderSubtle),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Notifications, contentDescription = null, tint = if (!n.isRead) palette.primary else palette.textMuted, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(n.title, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                            Text(n.message, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                        }
                    }
                }
            }
        }
    }
}
