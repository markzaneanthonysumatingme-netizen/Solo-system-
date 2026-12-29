package com.example.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.model.CountdownEntity
import com.example.ui.components.CircularClockTimePickerDialog
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyState
import com.example.ui.components.glassOutlinedFieldColors
import com.example.ui.components.GlassDialogSurface
import com.example.ui.components.LocalUse24HourFormat
import com.example.ui.components.MinimalCard
import com.example.ui.components.MinimalChip
import com.example.ui.components.MinimalTopBar
import com.example.ui.components.TimeSelectorField
import com.example.ui.components.glassFillColor
import com.example.ui.theme.AppColors
import com.example.util.DateTimeUtils
import kotlinx.coroutines.delay
import java.io.File

private enum class CountdownFilter(val label: String) {
    ACTIVE("Active"),
    UPCOMING("Upcoming"),
    COMPLETED("Completed"),
    ARCHIVED("Archived")
}

private val COUNTDOWN_CATEGORIES = listOf(
    "Personal Events", "Important Dates", "School Events", "Birthdays", "Holidays", "Goals", "Custom"
)

@Composable
fun CountdownsScreen(
    countdowns: List<CountdownEntity>,
    onSave: (CountdownEntity) -> Unit,
    onPin: (CountdownEntity) -> Unit,
    onArchive: (CountdownEntity) -> Unit,
    onDelete: (CountdownEntity) -> Unit,
    onBack: () -> Unit
) {
    var filter by remember { mutableStateOf(CountdownFilter.ACTIVE) }
    var editing by remember { mutableStateOf<CountdownEntity?>(null) }
    var showCreate by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<CountdownEntity?>(null) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val filtered = remember(countdowns, filter, nowMs) {
        when (filter) {
            CountdownFilter.ACTIVE -> countdowns.filter { !it.isArchived && it.targetEpochMs > nowMs }
            CountdownFilter.UPCOMING -> countdowns.filter { !it.isArchived && it.targetEpochMs > nowMs }.sortedBy { it.targetEpochMs }
            CountdownFilter.COMPLETED -> countdowns.filter { !it.isArchived && it.targetEpochMs <= nowMs }
            CountdownFilter.ARCHIVED -> countdowns.filter { it.isArchived }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("countdowns_screen")
    ) {
        MinimalTopBar(
            title = "Countdowns",
            onBack = onBack,
            trailing = {
                Button(
                    onClick = { showCreate = true },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.buttonColor, contentColor = AppColors.onButton),
                    modifier = Modifier.heightIn(min = 48.dp).padding(end = 8.dp).testTag("add_countdown_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New")
                }
            }
        )

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CountdownFilter.entries.forEach { f ->
                MinimalChip(f.label, filter == f, { filter = f })
            }
        }
        Spacer(Modifier.height(12.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (filtered.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Rounded.HourglassTop,
                        title = "No ${filter.label.lowercase()} countdowns",
                        message = "Create a countdown for important dates, goals, exams, or milestones.",
                        actionLabel = if (filter == CountdownFilter.ACTIVE) "New Countdown" else null,
                        onAction = { showCreate = true }
                    )
                }
            } else {
                items(filtered, key = { it.id }) { item ->
                    val parts = DateTimeUtils.calculateCountdownParts(item.targetEpochMs, nowMs)
                    val bmp = remember(item.customImagePath) {
                        if (item.customImagePath.isNotBlank() && File(item.customImagePath).exists()) {
                            runCatching { BitmapFactory.decodeFile(item.customImagePath)?.asImageBitmap() }.getOrNull()
                        } else null
                    }
                    MinimalCard(onClick = { editing = item }) {
                        if (bmp != null) {
                            Image(
                                bitmap = bmp,
                                contentDescription = item.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxWidth().height(110.dp).clip(RoundedCornerShape(12.dp))
                            )
                            Spacer(Modifier.height(10.dp))
                        }
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.category, style = MaterialTheme.typography.labelSmall, color = AppColors.primary)
                                Text(item.title, style = MaterialTheme.typography.titleLarge, color = AppColors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val use24Hour = LocalUse24HourFormat.current
                                val targetLabel = if (item.hasTargetTime) {
                                    DateTimeUtils.formatDateFromMs(
                                        item.targetEpochMs,
                                        if (use24Hour) "MMM d, yyyy · HH:mm" else "MMM d, yyyy · h:mm a"
                                    )
                                } else {
                                    "${DateTimeUtils.formatDateFromMs(item.targetEpochMs, "MMM d, yyyy")} · ${if (use24Hour) "00:00" else "12:00 AM"}"
                                }
                                Text(
                                    text = targetLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppColors.textSecondary
                                )
                            }
                            if (!item.isArchived) {
                                IconButton(onClick = { onPin(item) }) {
                                    Icon(
                                        Icons.Rounded.PushPin,
                                        contentDescription = if (item.isPinned) "Unpin" else "Pin to dashboard",
                                        tint = if (item.isPinned) AppColors.primary else AppColors.textMuted
                                    )
                                }
                            }
                            IconButton(onClick = { onArchive(item) }) {
                                Icon(Icons.Rounded.Archive, contentDescription = "Archive", tint = AppColors.textMuted, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { deleting = item }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = AppColors.danger, modifier = Modifier.size(18.dp))
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        if (parts.isCompleted) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = AppColors.success, modifier = Modifier.size(18.dp))
                                Text("Target date reached · Completed", style = MaterialTheme.typography.titleSmall, color = AppColors.success)
                            }
                        } else {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                listOf(
                                    parts.days.toString().padStart(2, '0') to "DAYS",
                                    parts.hours.toString().padStart(2, '0') to "HRS",
                                    parts.minutes.toString().padStart(2, '0') to "MIN",
                                    parts.seconds.toString().padStart(2, '0') to "SEC"
                                ).forEach { (v, u) ->
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .width(68.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(glassFillColor(baseColor = AppColors.secondaryBg))
                                            .padding(vertical = 8.dp)
                                    ) {
                                        Text(v, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = AppColors.textPrimary)
                                        Text(u, style = MaterialTheme.typography.labelSmall, color = AppColors.textMuted)
                                    }
                                }
                            }
                        }
                        if (item.description.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(item.description, style = MaterialTheme.typography.bodySmall, color = AppColors.textMuted)
                        }
                    }
                }
            }
        }
    }

    if (showCreate || editing != null) {
        CountdownEditorDialog(
            initial = editing,
            onSave = { onSave(it); showCreate = false; editing = null },
            onDismiss = { showCreate = false; editing = null }
        )
    }

    deleting?.let { target ->
        ConfirmDeleteDialog(
            title = "Delete Countdown",
            message = "Delete \"${target.title}\"?",
            onConfirm = { onDelete(target); deleting = null },
            onDismiss = { deleting = null }
        )
    }
}

@Composable
private fun CountdownEditorDialog(
    initial: CountdownEntity?,
    onSave: (CountdownEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val defaultDay = remember {
        initial?.let { DateTimeUtils.localEpochDay(it.targetEpochMs) } ?: (DateTimeUtils.localEpochDay() + 30L)
    }
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: COUNTDOWN_CATEGORIES.first()) }
    var targetDay by remember { mutableLongStateOf(defaultDay) }
    var hasTime by remember { mutableStateOf(initial?.hasTargetTime ?: false) }
    var hour by remember {
        mutableIntStateOf(
            if (initial?.hasTargetTime == true) {
                java.util.Calendar.getInstance().apply { timeInMillis = initial.targetEpochMs }.get(java.util.Calendar.HOUR_OF_DAY)
            } else 0
        )
    }
    var minute by remember {
        mutableIntStateOf(
            if (initial?.hasTargetTime == true) {
                java.util.Calendar.getInstance().apply { timeInMillis = initial.targetEpochMs }.get(java.util.Calendar.MINUTE)
            } else 0
        )
    }
    var isPinned by remember { mutableStateOf(initial?.isPinned ?: false) }
    var showClockPicker by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        GlassDialogSurface {
            Column(
                modifier = Modifier.padding(20.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(if (initial == null) "New Countdown" else "Edit Countdown", style = MaterialTheme.typography.titleLarge, color = AppColors.textPrimary)
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true, shape = RoundedCornerShape(16.dp), colors = glassOutlinedFieldColors(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description (optional)") }, shape = RoundedCornerShape(16.dp), colors = glassOutlinedFieldColors(), modifier = Modifier.fillMaxWidth())

                Text("Category", style = MaterialTheme.typography.labelLarge, color = AppColors.textSecondary)
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    COUNTDOWN_CATEGORIES.forEach { cat ->
                        MinimalChip(cat, category == cat, { category = cat })
                    }
                }

                Text("Target Date", style = MaterialTheme.typography.labelLarge, color = AppColors.textSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { targetDay -= 1 }, modifier = Modifier.heightIn(min = 48.dp)) { Text("−1d") }
                    Text(DateTimeUtils.formatDate(targetDay, "MMM d, yyyy"), style = MaterialTheme.typography.titleSmall, color = AppColors.textPrimary, modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = { targetDay += 1 }, modifier = Modifier.heightIn(min = 48.dp)) { Text("+1d") }
                    OutlinedButton(onClick = { targetDay += 30 }, modifier = Modifier.heightIn(min = 48.dp)) { Text("+30d") }
                }

                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Include Target Time", style = MaterialTheme.typography.bodyLarge, color = AppColors.textPrimary)
                        Text("Off defaults to 12:00 AM local time", style = MaterialTheme.typography.bodySmall, color = AppColors.textMuted)
                    }
                    Switch(checked = hasTime, onCheckedChange = { hasTime = it })
                }
                if (hasTime) {
                    TimeSelectorField(
                        label = "Target Time",
                        hour = hour,
                        minute = minute,
                        onClick = { showClockPicker = true },
                        testTag = "countdown_time_selector"
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Pin to Dashboard", style = MaterialTheme.typography.bodyLarge, color = AppColors.textPrimary)
                    Switch(checked = isPinned, onCheckedChange = { isPinned = it })
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel", color = AppColors.textSecondary) }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val targetMs = if (hasTime) DateTimeUtils.combineDayAndTimeMs(targetDay, hour, minute)
                            else DateTimeUtils.epochDayToLocalStartMs(targetDay)
                            onSave(
                                (initial ?: CountdownEntity(title = title, targetEpochMs = targetMs)).copy(
                                    title = title.trim(),
                                    description = description.trim(),
                                    category = category,
                                    targetEpochMs = targetMs,
                                    hasTargetTime = hasTime,
                                    isPinned = isPinned
                                )
                            )
                        },
                        enabled = title.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.buttonColor, contentColor = AppColors.onButton),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text("Save") }
                }
            }
        }
    }

    if (showClockPicker) {
        CircularClockTimePickerDialog(
            title = "Countdown Target Time",
            initialHour = hour,
            initialMinute = minute,
            onConfirm = { h, m -> hour = h; minute = m; showClockPicker = false },
            onDismiss = { showClockPicker = false }
        )
    }
}
