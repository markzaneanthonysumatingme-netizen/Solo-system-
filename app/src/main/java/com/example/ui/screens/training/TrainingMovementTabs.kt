package com.example.ui.screens.training

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ExerciseLibraryItem
import com.example.data.model.RoutineTemplate
import com.example.data.model.TrainingRoutineEntity
import com.example.data.repository.TrainingCatalog
import com.example.ui.components.GlassPillBadge
import com.example.ui.components.GlassSurfaceCard
import com.example.ui.components.MinimalChip
import com.example.ui.components.MovementIllustration
import com.example.ui.components.SectionHeader
import com.example.ui.theme.AppColors

/**
 * Shared polished layout for the dedicated Stretching, Yoga, and Mobility tabs.
 * Each displays its exact required sub-categories, guided sequences, custom routines,
 * and individual movements with illustrations, breathing cues, hold timers, and favorites.
 */
@Composable
fun TrainingMovementTab(
    domainCategory: String, // "Stretching", "Yoga", "Mobility"
    subCategories: List<String>,
    illustrationKey: String,
    customExercises: List<ExerciseLibraryItem>,
    customRoutines: List<TrainingRoutineEntity>,
    favoriteExerciseIds: Set<String>,
    onToggleFavoriteExercise: (String) -> Unit,
    onStartExerciseSequence: (title: String, category: String, items: List<ExerciseLibraryItem>) -> Unit,
    onStartTemplate: (RoutineTemplate) -> Unit,
    onStartRoutine: (TrainingRoutineEntity) -> Unit,
    onCreateCustomRoutine: (category: String) -> Unit
) {
    var selectedSub by remember { mutableStateOf("All") }

    val itemsInDomain = remember(domainCategory, customExercises) {
        (TrainingCatalog.builtInExercises + customExercises)
            .filter { it.category.equals(domainCategory, true) }
    }
    val filteredItems = remember(itemsInDomain, selectedSub, favoriteExerciseIds) {
        when (selectedSub) {
            "All" -> itemsInDomain
            "Favorites" -> itemsInDomain.filter { favoriteExerciseIds.contains(it.id) }
            else -> itemsInDomain.filter {
                it.subCategory.equals(selectedSub, true) || it.muscleGroup.equals(selectedSub, true)
            }
        }
    }
    val templates = remember(domainCategory) {
        TrainingCatalog.starterTemplates.filter { it.category.equals(domainCategory, true) }
    }
    val savedDomainRoutines = remember(customRoutines, domainCategory) {
        customRoutines.filter { it.category.equals(domainCategory, true) }
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Hero header card
        item {
            GlassSurfaceCard(accentBorderTint = AppColors.primary.copy(alpha = 0.45f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(domainCategory, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, color = AppColors.textPrimary)
                        val subtitle = when (domainCategory) {
                            "Stretching" -> "Guided hold timers with left & right side tracking."
                            "Yoga" -> "Calm poses, breath cues & restorative sequences."
                            else -> "Focused joint range & control drills."
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = AppColors.textSecondary)
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    if (filteredItems.isNotEmpty()) {
                                        val title = if (selectedSub == "All") "All $domainCategory" else "$selectedSub Session"
                                        onStartExerciseSequence(title, domainCategory, filteredItems)
                                    }
                                },
                                enabled = filteredItems.isNotEmpty(),
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(containerColor = AppColors.buttonColor, contentColor = AppColors.onButton),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Start Flow")
                            }
                            OutlinedButton(
                                onClick = { onCreateCustomRoutine(domainCategory) },
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(2.dp))
                                Text("Custom")
                            }
                        }
                    }
                    MovementIllustration(illustrationKey, size = 76.dp, tint = AppColors.primary)
                }
            }
        }

        // Sub-category chips
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MinimalChip("All", selectedSub == "All", { selectedSub = "All" })
                MinimalChip("Favorites", selectedSub == "Favorites", { selectedSub = "Favorites" })
                subCategories.forEach { sub ->
                    MinimalChip(sub, selectedSub == sub, { selectedSub = sub })
                }
            }
        }

        // Guided sequences
        if (selectedSub == "All" && templates.isNotEmpty()) {
            item { SectionHeader(title = "Guided Sequences") }
            items(templates, key = { it.id }) { tpl ->
                GlassSurfaceCard(padding = PaddingValues(14.dp), onClick = { onStartTemplate(tpl) }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        MovementIllustration(tpl.illustrationKey, size = 50.dp, tint = AppColors.primary)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tpl.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = AppColors.textPrimary)
                            Text(tpl.description, style = MaterialTheme.typography.bodySmall, color = AppColors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${tpl.exerciseIds.size} steps · ~${tpl.durationMinutes} min", style = MaterialTheme.typography.labelSmall, color = AppColors.primary)
                        }
                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Start sequence", tint = AppColors.primary)
                    }
                }
            }
        }

        // Saved custom routines in this domain
        if (selectedSub == "All" && savedDomainRoutines.isNotEmpty()) {
            item { SectionHeader(title = "Your $domainCategory Routines") }
            items(savedDomainRoutines, key = { "dom_rt_${it.id}" }) { r ->
                GlassSurfaceCard(padding = PaddingValues(14.dp), onClick = { onStartRoutine(r) }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(r.name, style = MaterialTheme.typography.titleSmall, color = AppColors.textPrimary)
                            Text("~${r.durationMinutes} min · Custom routine", style = MaterialTheme.typography.bodySmall, color = AppColors.textMuted)
                        }
                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Start routine", tint = AppColors.primary)
                    }
                }
            }
        }

        // Individual stretches / yoga poses / mobility drills
        item {
            val label = when (domainCategory) {
                "Stretching" -> "Stretches"
                "Yoga" -> "Yoga Poses"
                else -> "Mobility Drills"
            }
            SectionHeader(title = "$label (${filteredItems.size})")
        }
        if (filteredItems.isEmpty()) {
            item {
                GlassSurfaceCard {
                    Text(
                        if (selectedSub == "Favorites") "No favorites yet. Tap the heart icon on any item to save it here."
                        else "No movements in $selectedSub yet. Tap Custom to build your own.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AppColors.textSecondary
                    )
                }
            }
        } else {
            items(filteredItems, key = { it.id }) { ex ->
                val isFav = favoriteExerciseIds.contains(ex.id)
                GlassSurfaceCard(onClick = { onStartExerciseSequence(ex.name, domainCategory, listOf(ex)) }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        MovementIllustration(ex.illustrationKey, size = 56.dp, tint = AppColors.primary)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ex.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = AppColors.textPrimary)
                            if (ex.subCategory.isNotBlank()) {
                                Text(ex.subCategory, style = MaterialTheme.typography.labelSmall, color = AppColors.primary)
                            }
                            Spacer(Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                GlassPillBadge("${ex.defaultDurationSec}s hold", AppColors.primary.copy(alpha = 0.14f), AppColors.primary)
                                if (ex.isLeftRight) {
                                    GlassPillBadge("L / R", AppColors.inkMint.copy(alpha = 0.16f), AppColors.inkMint)
                                }
                            }
                        }
                        IconButton(onClick = { onToggleFavoriteExercise(ex.id) }) {
                            Icon(
                                if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = "Favorite",
                                tint = if (isFav) AppColors.inkPink else AppColors.textMuted
                            )
                        }
                    }
                    if (ex.instructions.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(ex.instructions, style = MaterialTheme.typography.bodySmall, color = AppColors.textSecondary)
                    }
                    if (ex.breathingCue.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text("Breath: ${ex.breathingCue}", style = MaterialTheme.typography.labelSmall, color = AppColors.primary)
                    }
                }
            }
        }
    }
}
