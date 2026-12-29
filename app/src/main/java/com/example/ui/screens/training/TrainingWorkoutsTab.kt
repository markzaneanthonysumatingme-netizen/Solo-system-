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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.model.ExerciseLibraryItem
import com.example.data.model.OptionalPresets
import com.example.data.model.RoutineTemplate
import com.example.data.model.TrackingType
import com.example.data.model.TrainingCategory
import com.example.data.model.TrainingJsonCodec
import com.example.data.model.TrainingRoutineEntity
import com.example.data.repository.TrainingCatalog
import com.example.ui.components.EmptyState
import com.example.ui.components.GlassDialogSurface
import com.example.ui.components.GlassIconBadge
import com.example.ui.components.GlassPillBadge
import com.example.ui.components.GlassSurfaceCard
import com.example.ui.components.MinimalChip
import com.example.ui.components.MovementIllustration
import com.example.ui.components.SectionHeader
import com.example.ui.components.glassOutlinedFieldColors
import com.example.ui.components.trainingCategoryIcon
import com.example.ui.theme.AppColors

@Composable
fun TrainingWorkoutsTab(
    routines: List<TrainingRoutineEntity>,
    favoriteRoutineIds: Set<String>,
    selectedCategoryFilter: String,
    onSelectCategoryFilter: (String) -> Unit,
    onCreateRoutine: () -> Unit,
    onOpenLibrary: () -> Unit,
    onStartRoutine: (TrainingRoutineEntity) -> Unit,
    onStartTemplate: (RoutineTemplate) -> Unit,
    onSaveTemplateAsRoutine: (RoutineTemplate) -> Unit,
    onEditRoutine: (TrainingRoutineEntity) -> Unit,
    onDuplicateRoutine: (TrainingRoutineEntity) -> Unit,
    onDeleteRoutine: (TrainingRoutineEntity) -> Unit,
    onToggleFavoriteRoutine: (Long) -> Unit,
    onScheduleRoutine: (TrainingRoutineEntity) -> Unit
) {
    var search by remember { mutableStateOf("") }

    val filteredRoutines = remember(routines, selectedCategoryFilter, search) {
        routines.filter { r ->
            val catMatch = selectedCategoryFilter == "All" ||
                r.category.equals(selectedCategoryFilter, true)
            val q = search.trim()
            val textMatch = q.isEmpty() ||
                r.name.contains(q, true) ||
                r.category.contains(q, true) ||
                r.exercisesText.contains(q, true)
            catMatch && textMatch
        }
    }

    val matchingTemplates = remember(selectedCategoryFilter, search) {
        TrainingCatalog.starterTemplates.filter { tpl ->
            val catMatch = selectedCategoryFilter == "All" || tpl.category.equals(selectedCategoryFilter, true)
            val q = search.trim()
            val textMatch = q.isEmpty() || tpl.name.contains(q, true) || tpl.description.contains(q, true)
            catMatch && textMatch
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Search & Action buttons
        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search routines...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = glassOutlinedFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onCreateRoutine,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.buttonColor, contentColor = AppColors.onButton),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("create_routine_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New Routine")
                }
                OutlinedButton(
                    onClick = onOpenLibrary,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("open_library_button")
                ) {
                    Icon(Icons.Rounded.LibraryBooks, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Library")
                }
            }
        }

        // All 11 Category Filter Chips
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MinimalChip("All", selectedCategoryFilter == "All", { onSelectCategoryFilter("All") })
                TrainingCategory.entries.forEach { cat ->
                    MinimalChip(
                        label = cat.label,
                        selected = selectedCategoryFilter.equals(cat.label, true),
                        onClick = { onSelectCategoryFilter(cat.label) }
                    )
                }
            }
        }

        // Selected category info card
        if (selectedCategoryFilter != "All") {
            val cat = TrainingCategory.fromLabel(selectedCategoryFilter)
            item {
                GlassSurfaceCard(padding = PaddingValues(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        GlassIconBadge(icon = trainingCategoryIcon(cat), tint = AppColors.primary, size = 38.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(cat.label, style = MaterialTheme.typography.titleSmall, color = AppColors.textPrimary)
                            Text(cat.description, style = MaterialTheme.typography.bodySmall, color = AppColors.textSecondary)
                        }
                    }
                }
            }
        }

        // User Routines
        item { SectionHeader(title = "Your Routines (${filteredRoutines.size})") }
        if (filteredRoutines.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Rounded.FitnessCenter,
                    title = if (routines.isEmpty()) "No custom routines yet" else "No matching routines",
                    message = "Create your own routine or start from a curated template below."
                )
            }
        } else {
            items(filteredRoutines, key = { "rt_${it.id}" }) { r ->
                val exercises = TrainingJsonCodec.decodeExercises(r.exercisesJson, r)
                val isFav = favoriteRoutineIds.contains(r.id.toString())
                val cat = TrainingCategory.fromLabel(r.category)
                GlassSurfaceCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        MovementIllustration(cat.illustrationKey, size = 54.dp, tint = AppColors.primary)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(r.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = AppColors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${cat.label} · ${exercises.size} exercises · ~${r.durationMinutes} min", style = MaterialTheme.typography.bodySmall, color = AppColors.textSecondary)
                        }
                        IconButton(onClick = { onToggleFavoriteRoutine(r.id) }) {
                            Icon(
                                if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = if (isFav) "Unfavorite routine" else "Favorite routine",
                                tint = if (isFav) AppColors.inkPink else AppColors.textMuted
                            )
                        }
                    }
                    if (exercises.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            exercises.joinToString(" · ") { it.name },
                            style = MaterialTheme.typography.bodySmall,
                            color = AppColors.textMuted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = { onStartRoutine(r) },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = AppColors.buttonColor, contentColor = AppColors.onButton),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Start")
                        }
                        IconButton(onClick = { onScheduleRoutine(r) }) {
                            Icon(Icons.Rounded.Schedule, contentDescription = "Schedule routine", tint = AppColors.textSecondary, modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = { onEditRoutine(r) }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit routine", tint = AppColors.textSecondary, modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = { onDuplicateRoutine(r) }) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Duplicate routine", tint = AppColors.textSecondary, modifier = Modifier.size(19.dp))
                        }
                        IconButton(onClick = { onDeleteRoutine(r) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete routine", tint = AppColors.danger, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }

        // Built-in Templates
        if (matchingTemplates.isNotEmpty()) {
            item { SectionHeader(title = "Starter Templates") }
            items(matchingTemplates, key = { it.id }) { tpl ->
                GlassSurfaceCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        MovementIllustration(tpl.illustrationKey, size = 54.dp, tint = AppColors.primary)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tpl.name, style = MaterialTheme.typography.titleMedium, color = AppColors.textPrimary)
                            Text(tpl.description, style = MaterialTheme.typography.bodySmall, color = AppColors.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(4.dp))
                            Text("${tpl.category} · ${tpl.exerciseIds.size} items · ~${tpl.durationMinutes} min", style = MaterialTheme.typography.labelSmall, color = AppColors.primary)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onStartTemplate(tpl) },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = AppColors.buttonColor, contentColor = AppColors.onButton),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Start")
                        }
                        OutlinedButton(
                            onClick = { onSaveTemplateAsRoutine(tpl) },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("Save Copy") }
                    }
                }
            }
        }
    }
}

/**
 * Full searchable & filterable Exercise Library modal with custom exercise creation and favorites.
 */
@Composable
fun ExerciseLibraryDialog(
    customExercises: List<ExerciseLibraryItem>,
    favoriteIds: Set<String>,
    onToggleFavorite: (String) -> Unit,
    onSaveCustomExercise: (ExerciseLibraryItem) -> Unit,
    onDeleteCustomExercise: (String) -> Unit,
    pickMode: Boolean = false,
    onPickExercise: ((ExerciseLibraryItem) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    var search by remember { mutableStateOf("") }
    var catFilter by remember { mutableStateOf("All") }
    var equipFilter by remember { mutableStateOf("All") }
    var onlyFavorites by remember { mutableStateOf(false) }
    var showCustomCreator by remember { mutableStateOf(false) }
    var inspecting by remember { mutableStateOf<ExerciseLibraryItem?>(null) }

    val allItems = remember(customExercises) { customExercises + TrainingCatalog.builtInExercises }
    val filtered = remember(allItems, search, catFilter, equipFilter, onlyFavorites, favoriteIds) {
        allItems.filter { ex ->
            val q = search.trim()
            val matchQ = q.isEmpty() || ex.name.contains(q, true) || ex.muscleGroup.contains(q, true) || ex.category.contains(q, true)
            val matchCat = catFilter == "All" || ex.category.equals(catFilter, true)
            val matchEq = equipFilter == "All" || ex.equipment.equals(equipFilter, true)
            val matchFav = !onlyFavorites || favoriteIds.contains(ex.id)
            matchQ && matchCat && matchEq && matchFav
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        GlassDialogSurface(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (pickMode) "Add Exercise" else "Exercise Library", style = MaterialTheme.typography.titleLarge, color = AppColors.textPrimary)
                    TextButton(onClick = { showCustomCreator = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(2.dp))
                        Text("Custom")
                    }
                }
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search name, muscle, category...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = glassOutlinedFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MinimalChip("All", catFilter == "All", { catFilter = "All" })
                    MinimalChip("Favorites", onlyFavorites, { onlyFavorites = !onlyFavorites })
                    TrainingCategory.entries.filter { it != TrainingCategory.CUSTOM }.forEach { c ->
                        MinimalChip(c.label, catFilter == c.label, { catFilter = c.label })
                    }
                }
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("All", "Bodyweight", "Mat", "Dumbbell", "Barbell", "Kettlebell", "Pull-up Bar").forEach { eq ->
                        MinimalChip(eq, equipFilter == eq, { equipFilter = eq })
                    }
                }
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.id }) { ex ->
                        val isFav = favoriteIds.contains(ex.id)
                        GlassSurfaceCard(
                            padding = PaddingValues(12.dp),
                            onClick = {
                                if (pickMode && onPickExercise != null) {
                                    onPickExercise(ex)
                                } else {
                                    inspecting = ex
                                }
                            }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                MovementIllustration(ex.illustrationKey, size = 44.dp, tint = AppColors.primary)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(ex.name, style = MaterialTheme.typography.titleSmall, color = AppColors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${ex.category} · ${ex.muscleGroup} · ${ex.equipment}", style = MaterialTheme.typography.labelSmall, color = AppColors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${ex.difficulty} · ${ex.trackingType.label}", style = MaterialTheme.typography.labelSmall, color = AppColors.primary)
                                }
                                IconButton(onClick = { onToggleFavorite(ex.id) }) {
                                    Icon(
                                        if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                        contentDescription = "Favorite exercise",
                                        tint = if (isFav) AppColors.inkPink else AppColors.textMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Close", color = AppColors.primary)
                    }
                }
            }
        }
    }

    if (showCustomCreator) {
        CustomExerciseCreatorDialog(
            onSave = {
                onSaveCustomExercise(it)
                showCustomCreator = false
            },
            onDismiss = { showCustomCreator = false }
        )
    }

    inspecting?.let { ex ->
        Dialog(onDismissRequest = { inspecting = null }) {
            GlassDialogSurface {
                Column(modifier = Modifier.padding(20.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        MovementIllustration(ex.illustrationKey, size = 68.dp, tint = AppColors.primary)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ex.name, style = MaterialTheme.typography.titleLarge, color = AppColors.textPrimary)
                            Text("${ex.category} · ${ex.muscleGroup}", style = MaterialTheme.typography.bodySmall, color = AppColors.primary)
                            Text("${ex.equipment} · ${ex.difficulty}", style = MaterialTheme.typography.labelSmall, color = AppColors.textMuted)
                        }
                    }
                    if (ex.isLeftRight) {
                        GlassPillBadge("Left & Right Side", AppColors.primary.copy(alpha = 0.14f), AppColors.primary)
                    }
                    if (ex.instructions.isNotBlank()) {
                        Text("Instructions", style = MaterialTheme.typography.labelLarge, color = AppColors.textSecondary)
                        Text(ex.instructions, style = MaterialTheme.typography.bodyMedium, color = AppColors.textPrimary)
                    }
                    if (ex.breathingCue.isNotBlank()) {
                        Text("Breathing", style = MaterialTheme.typography.labelLarge, color = AppColors.textSecondary)
                        Text(ex.breathingCue, style = MaterialTheme.typography.bodyMedium, color = AppColors.primary)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        if (ex.isCustom) {
                            TextButton(onClick = { onDeleteCustomExercise(ex.id); inspecting = null }, modifier = Modifier.heightIn(min = 48.dp)) {
                                Text("Delete", color = AppColors.danger)
                            }
                        }
                        TextButton(onClick = { inspecting = null }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text("Done", color = AppColors.primary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomExerciseCreatorDialog(
    onSave: (ExerciseLibraryItem) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Strength") }
    var muscle by remember { mutableStateOf("Full Body") }
    var equipment by remember { mutableStateOf("Bodyweight") }
    var difficulty by remember { mutableStateOf("Beginner") }
    var tracking by remember { mutableStateOf(TrackingType.REPS) }
    var instructions by remember { mutableStateOf("") }
    var isLeftRight by remember { mutableStateOf(false) }
    var durationSec by remember { mutableIntStateOf(45) }

    Dialog(onDismissRequest = onDismiss) {
        GlassDialogSurface {
            Column(
                modifier = Modifier.padding(20.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("New Custom Exercise", style = MaterialTheme.typography.titleLarge, color = AppColors.textPrimary)
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Exercise name") }, singleLine = true, shape = RoundedCornerShape(16.dp), colors = glassOutlinedFieldColors(), modifier = Modifier.fillMaxWidth())
                Text("Category", style = MaterialTheme.typography.labelLarge, color = AppColors.textSecondary)
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TrainingCategory.entries.forEach { c ->
                        MinimalChip(c.label, category == c.label, {
                            category = c.label
                            tracking = c.defaultTracking
                        })
                    }
                }
                Text("Tracking Format", style = MaterialTheme.typography.labelLarge, color = AppColors.textSecondary)
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TrackingType.entries.forEach { t ->
                        MinimalChip(t.label, tracking == t, { tracking = t })
                    }
                }
                OutlinedTextField(value = muscle, onValueChange = { muscle = it }, label = { Text("Muscle / Movement group") }, singleLine = true, shape = RoundedCornerShape(16.dp), colors = glassOutlinedFieldColors(), modifier = Modifier.fillMaxWidth())
                Text("Equipment", style = MaterialTheme.typography.labelLarge, color = AppColors.textSecondary)
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OptionalPresets.equipments.take(8).forEach { eq ->
                        MinimalChip(eq, equipment == eq, { equipment = eq })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OptionalPresets.difficulties.forEach { d ->
                        MinimalChip(d, difficulty == d, { difficulty = d }, Modifier.weight(1f))
                    }
                }
                if (tracking.isTimed) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Default Hold: ${durationSec}s", style = MaterialTheme.typography.bodyMedium, color = AppColors.textPrimary, modifier = Modifier.weight(1f))
                        OutlinedButton(onClick = { durationSec = (durationSec - 15).coerceAtLeast(15) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("−15") }
                        OutlinedButton(onClick = { durationSec = (durationSec + 15).coerceAtMost(300) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("+15") }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Left & Right Side", style = MaterialTheme.typography.bodyMedium, color = AppColors.textPrimary)
                    Switch(checked = isLeftRight, onCheckedChange = { isLeftRight = it })
                }
                OutlinedTextField(value = instructions, onValueChange = { instructions = it }, label = { Text("Instructions (optional)") }, shape = RoundedCornerShape(16.dp), colors = glassOutlinedFieldColors(), modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel", color = AppColors.textSecondary) }
                    Button(
                        onClick = {
                            onSave(
                                ExerciseLibraryItem(
                                    name = name.trim(),
                                    category = category,
                                    muscleGroup = muscle.trim().ifBlank { "Full Body" },
                                    equipment = equipment,
                                    difficulty = difficulty,
                                    trackingType = tracking,
                                    defaultDurationSec = durationSec,
                                    instructions = instructions.trim(),
                                    isLeftRight = isLeftRight,
                                    illustrationKey = TrainingCategory.fromLabel(category).illustrationKey,
                                    isCustom = true
                                )
                            )
                        },
                        enabled = name.isNotBlank(),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text("Save") }
                }
            }
        }
    }
}
