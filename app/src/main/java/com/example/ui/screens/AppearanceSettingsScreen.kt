package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.model.CustomThemeEntity
import com.example.data.model.UserProfileEntity
import com.example.data.repository.TimeFormatMode
import com.example.ui.components.CircularClockTimePickerDialog
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.GlassDialogSurface
import com.example.ui.components.MinimalCard
import com.example.ui.components.MinimalChip
import com.example.ui.components.MinimalTopBar
import com.example.ui.components.TimeRangeSelectorRow
import com.example.ui.components.glassOutlinedFieldColors
import com.example.ui.theme.AccentPreset
import com.example.ui.theme.AppColors
import com.example.ui.theme.AppearanceMode
import com.example.ui.theme.BackgroundPreset
import com.example.ui.theme.BuiltInThemePreset
import com.example.ui.theme.CardBorderStyle
import com.example.ui.theme.CustomThemeTokens
import com.example.ui.theme.GlassAppearanceConfig
import com.example.ui.theme.GlassSurfaceStyle
import com.example.ui.theme.LightBackgroundPreset
import com.example.util.DateTimeUtils

@Composable
fun AppearanceSettingsScreen(
    profile: UserProfileEntity,
    customThemes: List<CustomThemeEntity>,
    glassConfig: GlassAppearanceConfig = GlassAppearanceConfig(),
    timeFormatMode: TimeFormatMode = TimeFormatMode.TWELVE_HOUR,
    onSetTimeFormatMode: (TimeFormatMode) -> Unit = {},
    onSetMode: (AppearanceMode) -> Unit,
    onSetDarkBg: (BackgroundPreset) -> Unit,
    onSetLightBg: (LightBackgroundPreset) -> Unit,
    onSetAccent: (AccentPreset, Long) -> Unit,
    onSetGlassStyle: (GlassSurfaceStyle) -> Unit,
    onSetGlassOpacity: (Float) -> Unit = {},
    onSetGlassBlur: (Float) -> Unit = {},
    onSetCardBorderStyle: (CardBorderStyle) -> Unit = {},
    onSetAmbientLighting: (Boolean) -> Unit = {},
    onUpdateSchedule: (Boolean, Int, Int, Int, Int) -> Unit,
    onApplyBuiltInPreset: (BuiltInThemePreset) -> Unit,
    onSaveCustomTheme: (Long, String, CustomThemeTokens) -> Unit,
    onApplyCustomTheme: (CustomThemeEntity) -> Unit,
    onDeleteCustomTheme: (CustomThemeEntity) -> Unit,
    onResetAppearance: () -> Unit,
    onBack: () -> Unit
) {
    val currentMode = AppearanceMode.fromName(profile.appearanceMode)
    val currentDarkBg = BackgroundPreset.fromName(profile.backgroundPreset)
    val currentLightBg = LightBackgroundPreset.fromName(profile.lightBackgroundPreset)
    val currentAccent = AccentPreset.fromName(profile.accentPreset)
    val currentGlass = GlassSurfaceStyle.fromName(profile.glassStyle)

    var showCustomEditor by remember { mutableStateOf(false) }
    var editingCustom by remember { mutableStateOf<CustomThemeEntity?>(null) }
    var deletingCustom by remember { mutableStateOf<CustomThemeEntity?>(null) }
    var pickingAccentHex by remember { mutableStateOf(false) }
    var pickingScheduleField by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("appearance_screen")
    ) {
        MinimalTopBar(
            title = "Appearance & Theme",
            onBack = onBack,
            trailing = {
                IconButton(onClick = onResetAppearance) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset appearance", tint = AppColors.textSecondary)
                }
            }
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Live Frosted Glass Preview Card
            item {
                MinimalCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Live Preview", style = MaterialTheme.typography.titleMedium, color = AppColors.textPrimary)
                            Text(
                                "${currentMode.displayName} · ${currentGlass.displayName} · ${glassConfig.cardBorderStyle.displayName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = AppColors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(AppColors.primary)
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = AppColors.primarySoft,
                            border = BorderStroke(0.8.dp, AppColors.primary.copy(alpha = 0.28f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("Sample Card", style = MaterialTheme.typography.labelLarge, color = AppColors.textPrimary)
                                Text("Readable glass", style = MaterialTheme.typography.bodySmall, color = AppColors.textSecondary)
                            }
                        }
                        Button(
                            onClick = {},
                            enabled = false,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                disabledContainerColor = AppColors.buttonColor,
                                disabledContentColor = AppColors.onButton
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Action", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            // Mode Selection
            item {
                MinimalCard {
                    Text("Appearance Mode", style = MaterialTheme.typography.titleMedium, color = AppColors.textPrimary)
                    Spacer(Modifier.height(10.dp))
                    AppearanceMode.entries.chunked(2).forEach { pair ->
                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { m ->
                                MinimalChip(m.displayName, currentMode == m, { onSetMode(m) }, Modifier.weight(1f), testTag = "mode_${m.name.lowercase()}")
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Scheduled Light/Dark", style = MaterialTheme.typography.bodyMedium, color = AppColors.textPrimary)
                            Text(
                                "Light ${DateTimeUtils.formatTime(profile.lightStartHour, profile.lightStartMinute)} – ${DateTimeUtils.formatTime(profile.lightEndHour, profile.lightEndMinute)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = AppColors.textSecondary
                            )
                        }
                        Switch(
                            checked = profile.autoSwitchEnabled,
                            onCheckedChange = {
                                onUpdateSchedule(it, profile.lightStartHour, profile.lightStartMinute, profile.lightEndHour, profile.lightEndMinute)
                            }
                        )
                    }
                    if (profile.autoSwitchEnabled) {
                        Spacer(Modifier.height(8.dp))
                        TimeRangeSelectorRow(
                            startLabel = "Light start",
                            startHour = profile.lightStartHour,
                            startMinute = profile.lightStartMinute,
                            onPickStart = { pickingScheduleField = "START" },
                            endLabel = "Light end",
                            endHour = profile.lightEndHour,
                            endMinute = profile.lightEndMinute,
                            onPickEnd = { pickingScheduleField = "END" },
                            startTestTag = "appearance_light_start_selector",
                            endTestTag = "appearance_light_end_selector"
                        )
                    }
                }
            }

            // Time Format (12-Hour / 24-Hour / Regional)
            item {
                MinimalCard {
                    Text("Clock & Time Format", style = MaterialTheme.typography.titleMedium, color = AppColors.textPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text("Applies to the circular clock picker, alarms, schedules, and reminders.", style = MaterialTheme.typography.bodySmall, color = AppColors.textSecondary)
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TimeFormatMode.entries.forEach { mode ->
                            MinimalChip(
                                label = mode.label,
                                selected = timeFormatMode == mode,
                                onClick = { onSetTimeFormatMode(mode) },
                                modifier = Modifier.weight(1f),
                                testTag = "time_format_${mode.name.lowercase()}"
                            )
                        }
                    }
                }
            }

            // 10 Built-In Theme Presets
            item {
                MinimalCard {
                    Text("Built-In Theme Presets", style = MaterialTheme.typography.titleMedium, color = AppColors.textPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text("10 curated presets that apply immediately.", style = MaterialTheme.typography.bodySmall, color = AppColors.textSecondary)
                    Spacer(Modifier.height(10.dp))
                    BuiltInThemePreset.entries.chunked(3).forEach { row ->
                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { preset ->
                                val selected = profile.activeThemePreset == preset.name
                                Surface(
                                    onClick = { onApplyBuiltInPreset(preset) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color((preset.tokens.mainBackground or 0xFF000000L).toInt()),
                                    border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) AppColors.primary else AppColors.borderSubtle),
                                    modifier = Modifier.weight(1f).height(64.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(8.dp),
                                        verticalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(12.dp)
                                                .clip(CircleShape)
                                                .background(Color((preset.tokens.accent or 0xFF000000L).toInt()))
                                        )
                                        Text(
                                            preset.displayName,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color((preset.tokens.primaryText or 0xFF000000L).toInt()),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Dark Backgrounds
            item {
                MinimalCard {
                    Text("Dark Mode Backgrounds", style = MaterialTheme.typography.titleMedium, color = AppColors.textPrimary)
                    Spacer(Modifier.height(10.dp))
                    BackgroundPreset.entries.chunked(2).forEach { row ->
                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { bg ->
                                val sel = currentDarkBg == bg && profile.activeThemePreset.isEmpty()
                                Surface(
                                    onClick = { onSetDarkBg(bg) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = bg.bgColor,
                                    border = BorderStroke(if (sel) 2.dp else 1.dp, if (sel) AppColors.primary else bg.borderColor),
                                    modifier = Modifier.weight(1f).height(52.dp)
                                ) {
                                    Row(modifier = Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(bg.displayName, style = MaterialTheme.typography.labelLarge, color = Color(0xFFF4F5F7))
                                        if (sel) Icon(Icons.Rounded.Check, contentDescription = null, tint = AppColors.primary, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Light Backgrounds
            item {
                MinimalCard {
                    Text("Light Mode Backgrounds", style = MaterialTheme.typography.titleMedium, color = AppColors.textPrimary)
                    Spacer(Modifier.height(10.dp))
                    LightBackgroundPreset.entries.chunked(2).forEach { row ->
                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { bg ->
                                val sel = currentLightBg == bg && profile.activeThemePreset.isEmpty()
                                Surface(
                                    onClick = { onSetLightBg(bg) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = bg.bgColor,
                                    border = BorderStroke(if (sel) 2.dp else 1.dp, if (sel) AppColors.primary else bg.borderColor),
                                    modifier = Modifier.weight(1f).height(52.dp)
                                ) {
                                    Row(modifier = Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(bg.displayName, style = MaterialTheme.typography.labelLarge, color = Color(0xFF111827))
                                        if (sel) Icon(Icons.Rounded.Check, contentDescription = null, tint = AppColors.primary, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Accent Color & Custom Picker
            item {
                MinimalCard {
                    Text("Accent Color", style = MaterialTheme.typography.titleMedium, color = AppColors.textPrimary)
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AccentPreset.entries.filter { it != AccentPreset.CUSTOM }.forEach { ap ->
                            val sel = currentAccent == ap
                            val c = ap.resolveColor(profile.customAccentArgb)
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(c)
                                    .border(if (sel) 3.dp else 1.dp, if (sel) AppColors.textPrimary else AppColors.borderSubtle, CircleShape)
                                    .clickable { onSetAccent(ap, ap.colorArgb) },
                                contentAlignment = Alignment.Center
                            ) {
                                if (sel) {
                                    Icon(Icons.Rounded.Check, contentDescription = ap.displayName, tint = com.example.ui.theme.contrastingContentColor(c), modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(onClick = { pickingAccentHex = true }, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text("Custom Accent (HSV / HEX)")
                    }
                }
            }

            // Glassmorphism Controls (Surface Style, Transparency, Blur, Border, Ambient Lighting)
            item {
                MinimalCard {
                    Text("Glass & Card Appearance", style = MaterialTheme.typography.titleMedium, color = AppColors.textPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text("Fine-tune frosted glass depth across every screen.", style = MaterialTheme.typography.bodySmall, color = AppColors.textSecondary)
                    Spacer(Modifier.height(12.dp))

                    Text("Card Surface Style", style = MaterialTheme.typography.labelLarge, color = AppColors.textSecondary)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassSurfaceStyle.entries.forEach { st ->
                            MinimalChip(st.displayName, currentGlass == st, { onSetGlassStyle(st) }, Modifier.weight(1f), testTag = "glass_style_${st.name.lowercase()}")
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Glass Transparency", style = MaterialTheme.typography.labelLarge, color = AppColors.textSecondary)
                        Text("${((1f - glassConfig.glassOpacity) * 100f).toInt()}% sheer", style = MaterialTheme.typography.labelSmall, color = AppColors.primary)
                    }
                    Slider(
                        value = glassConfig.glassOpacity,
                        onValueChange = onSetGlassOpacity,
                        valueRange = 0.28f..0.92f,
                        modifier = Modifier.testTag("glass_opacity_slider")
                    )

                    Spacer(Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Blur & Depth Intensity", style = MaterialTheme.typography.labelLarge, color = AppColors.textSecondary)
                        Text("${(glassConfig.blurIntensity * 100f).toInt()}%", style = MaterialTheme.typography.labelSmall, color = AppColors.primary)
                    }
                    Slider(
                        value = glassConfig.blurIntensity,
                        onValueChange = onSetGlassBlur,
                        valueRange = 0.15f..1.0f,
                        modifier = Modifier.testTag("glass_blur_slider")
                    )

                    Spacer(Modifier.height(8.dp))
                    Text("Card Border Highlight", style = MaterialTheme.typography.labelLarge, color = AppColors.textSecondary)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CardBorderStyle.entries.forEach { bs ->
                            MinimalChip(bs.displayName, glassConfig.cardBorderStyle == bs, { onSetCardBorderStyle(bs) }, Modifier.weight(1f), testTag = "border_style_${bs.name.lowercase()}")
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Ambient Background Lighting", style = MaterialTheme.typography.bodyMedium, color = AppColors.textPrimary)
                            Text("Subtle diffused accent glow behind glass panels", style = MaterialTheme.typography.bodySmall, color = AppColors.textSecondary)
                        }
                        Switch(
                            checked = glassConfig.ambientLightingEnabled,
                            onCheckedChange = onSetAmbientLighting,
                            modifier = Modifier.testTag("ambient_lighting_switch")
                        )
                    }
                }
            }

            // Custom Themes Manager (12 editable tokens)
            item {
                MinimalCard {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Custom Themes (12 Tokens)", style = MaterialTheme.typography.titleMedium, color = AppColors.textPrimary)
                            Text("Create, save, preview, edit, and switch multiple themes.", style = MaterialTheme.typography.bodySmall, color = AppColors.textSecondary)
                        }
                        Button(
                            onClick = { editingCustom = null; showCustomEditor = true },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AppColors.buttonColor, contentColor = AppColors.onButton),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("New")
                        }
                    }
                    if (customThemes.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        customThemes.forEach { ct ->
                            val isActive = profile.activeCustomThemeId == ct.id && currentMode == AppearanceMode.CUSTOM
                            Surface(
                                onClick = { onApplyCustomTheme(ct) },
                                shape = RoundedCornerShape(12.dp),
                                color = Color((ct.mainBackground or 0xFF000000L).toInt()),
                                border = BorderStroke(if (isActive) 2.dp else 1.dp, if (isActive) AppColors.primary else AppColors.borderSubtle),
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                            ) {
                                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(modifier = Modifier.size(20.dp).clip(CircleShape).background(Color((ct.accent or 0xFF000000L).toInt())))
                                    Spacer(Modifier.width(10.dp))
                                    Text(ct.name, style = MaterialTheme.typography.titleSmall, color = Color((ct.primaryText or 0xFF000000L).toInt()), modifier = Modifier.weight(1f))
                                    IconButton(onClick = { editingCustom = ct; showCustomEditor = true }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit theme", tint = Color((ct.secondaryText or 0xFF000000L).toInt()), modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { deletingCustom = ct }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete theme", tint = AppColors.danger, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (pickingAccentHex) {
        HexColorPickerDialog(
            title = "Custom Accent Color",
            initialArgb = profile.customAccentArgb,
            onSelect = { argb -> onSetAccent(AccentPreset.CUSTOM, argb); pickingAccentHex = false },
            onDismiss = { pickingAccentHex = false }
        )
    }

    if (showCustomEditor) {
        CustomThemeEditorDialog(
            initial = editingCustom,
            onSave = { id, name, tokens -> onSaveCustomTheme(id, name, tokens); showCustomEditor = false },
            onDismiss = { showCustomEditor = false }
        )
    }

    deletingCustom?.let { ct ->
        ConfirmDeleteDialog(
            title = "Delete Custom Theme",
            message = "Delete \"${ct.name}\"?",
            onConfirm = { onDeleteCustomTheme(ct); deletingCustom = null },
            onDismiss = { deletingCustom = null }
        )
    }

    pickingScheduleField?.let { field ->
        val isStart = field == "START"
        CircularClockTimePickerDialog(
            title = if (isStart) "Light Mode Start" else "Light Mode End",
            initialHour = if (isStart) profile.lightStartHour else profile.lightEndHour,
            initialMinute = if (isStart) profile.lightStartMinute else profile.lightEndMinute,
            onConfirm = { h, m ->
                if (isStart) {
                    onUpdateSchedule(true, h, m, profile.lightEndHour, profile.lightEndMinute)
                } else {
                    onUpdateSchedule(true, profile.lightStartHour, profile.lightStartMinute, h, m)
                }
                pickingScheduleField = null
            },
            onDismiss = { pickingScheduleField = null }
        )
    }
}

@Composable
private fun HexColorPickerDialog(
    title: String,
    initialArgb: Long,
    onSelect: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val initHex = remember(initialArgb) { String.format("%06X", (initialArgb and 0xFFFFFFL)) }
    var hexInput by remember { mutableStateOf(initHex) }
    val initColor = Color((initialArgb or 0xFF000000L).toInt())
    val hsv = remember {
        val arr = FloatArray(3)
        android.graphics.Color.RGBToHSV((initColor.red * 255).toInt(), (initColor.green * 255).toInt(), (initColor.blue * 255).toInt(), arr)
        arr
    }
    var hue by remember { mutableFloatStateOf(hsv[0]) }
    var sat by remember { mutableFloatStateOf(hsv[1]) }
    var value by remember { mutableFloatStateOf(hsv[2]) }
    val liveInt = android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, value))
    val liveArgb = (liveInt.toLong() and 0xFFFFFFFFL) or 0xFF000000L

    Dialog(onDismissRequest = onDismiss) {
        GlassDialogSurface {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(title, style = MaterialTheme.typography.titleLarge, color = AppColors.textPrimary)
                Box(modifier = Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(12.dp)).background(Color(liveInt)))
                Text("Hue", style = MaterialTheme.typography.labelSmall, color = AppColors.textSecondary)
                Slider(value = hue, onValueChange = { hue = it; hexInput = String.format("%06X", android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, value)) and 0xFFFFFF) }, valueRange = 0f..360f)
                Text("Saturation", style = MaterialTheme.typography.labelSmall, color = AppColors.textSecondary)
                Slider(value = sat, onValueChange = { sat = it; hexInput = String.format("%06X", android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, value)) and 0xFFFFFF) }, valueRange = 0f..1f)
                Text("Brightness", style = MaterialTheme.typography.labelSmall, color = AppColors.textSecondary)
                Slider(value = value, onValueChange = { value = it; hexInput = String.format("%06X", android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, value)) and 0xFFFFFF) }, valueRange = 0.05f..1f)
                OutlinedTextField(
                    value = hexInput,
                    onValueChange = { raw ->
                        val cleaned = raw.uppercase().filter { it in '0'..'9' || it in 'A'..'F' }.take(6)
                        hexInput = cleaned
                        if (cleaned.length == 6) {
                            val parsed = runCatching { android.graphics.Color.parseColor("#$cleaned") }.getOrNull()
                            if (parsed != null) {
                                val a = FloatArray(3)
                                android.graphics.Color.colorToHSV(parsed, a)
                                hue = a[0]; sat = a[1]; value = a[2]
                            }
                        }
                    },
                    label = { Text("HEX (#RRGGBB)") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = glassOutlinedFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel", color = AppColors.textSecondary) }
                    Button(onClick = { onSelect(liveArgb) }, shape = RoundedCornerShape(12.dp), modifier = Modifier.heightIn(min = 48.dp)) { Text("Apply") }
                }
            }
        }
    }
}

@Composable
private fun CustomThemeEditorDialog(
    initial: CustomThemeEntity?,
    onSave: (Long, String, CustomThemeTokens) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "My Theme") }
    var tokens by remember { mutableStateOf(initial?.toTokens() ?: CustomThemeTokens()) }
    var editingTokenKey by remember { mutableStateOf<String?>(null) }

    val tokenEntries: List<Triple<String, String, Long>> = listOf(
        Triple("mainBackground", "Main Background", tokens.mainBackground),
        Triple("secondaryBackground", "Secondary Background", tokens.secondaryBackground),
        Triple("surface", "Card Surface", tokens.surface),
        Triple("primaryText", "Primary Text", tokens.primaryText),
        Triple("secondaryText", "Secondary Text", tokens.secondaryText),
        Triple("accent", "Accent", tokens.accent),
        Triple("buttonColor", "Button Fill", tokens.buttonColor),
        Triple("navBackground", "Bottom Nav Background", tokens.navBackground),
        Triple("navActiveIndicator", "Nav Active Pill", tokens.navActiveIndicator),
        Triple("borderDivider", "Border / Divider", tokens.borderDivider),
        Triple("progressIndicator", "Progress Indicator", tokens.progressIndicator),
        Triple("interactiveControl", "Interactive Control", tokens.interactiveControl)
    )

    Dialog(onDismissRequest = onDismiss) {
        GlassDialogSurface {
            Column(
                modifier = Modifier.padding(20.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(if (initial == null) "Create Custom Theme" else "Edit Custom Theme", style = MaterialTheme.typography.titleLarge, color = AppColors.textPrimary)
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Theme name") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = glassOutlinedFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                // Live Preview
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color((tokens.mainBackground or 0xFF000000L).toInt()),
                    border = BorderStroke(1.dp, Color((tokens.borderDivider or 0xFF000000L).toInt())),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Live Preview", style = MaterialTheme.typography.titleSmall, color = Color((tokens.primaryText or 0xFF000000L).toInt()))
                        Surface(shape = RoundedCornerShape(10.dp), color = Color((tokens.surface or 0xFF000000L).toInt())) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Sample card text", style = MaterialTheme.typography.bodySmall, color = Color((tokens.secondaryText or 0xFF000000L).toInt()))
                                Box(modifier = Modifier.fillMaxWidth(0.7f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(Color((tokens.progressIndicator or 0xFF000000L).toInt())))
                                Box(modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Color((tokens.buttonColor or 0xFF000000L).toInt())).padding(horizontal = 12.dp, vertical = 4.dp)) {
                                    Text("Action", style = MaterialTheme.typography.labelSmall, color = com.example.ui.theme.contrastingContentColor(Color((tokens.buttonColor or 0xFF000000L).toInt())))
                                }
                            }
                        }
                    }
                }

                tokenEntries.forEach { (key, label, value) ->
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { editingTokenKey = key }.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(label, style = MaterialTheme.typography.bodyMedium, color = AppColors.textPrimary)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("#${String.format("%06X", value and 0xFFFFFFL)}", style = MaterialTheme.typography.labelSmall, color = AppColors.textMuted)
                            Box(modifier = Modifier.size(28.dp).clip(CircleShape).background(Color((value or 0xFF000000L).toInt())).border(1.dp, AppColors.borderSubtle, CircleShape))
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = { tokens = CustomThemeTokens() }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Reset", color = AppColors.danger) }
                    Row {
                        TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel", color = AppColors.textSecondary) }
                        Button(
                            onClick = { onSave(initial?.id ?: 0L, name.trim().ifBlank { "Custom Theme" }, tokens) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("Save") }
                    }
                }
            }
        }
    }

    editingTokenKey?.let { key ->
        val currentVal = tokenEntries.firstOrNull { it.first == key }?.third ?: 0xFF3B82F6L
        val currentLabel = tokenEntries.firstOrNull { it.first == key }?.second ?: key
        HexColorPickerDialog(
            title = currentLabel,
            initialArgb = currentVal,
            onSelect = { c ->
                tokens = when (key) {
                    "mainBackground" -> tokens.copy(mainBackground = c)
                    "secondaryBackground" -> tokens.copy(secondaryBackground = c)
                    "surface" -> tokens.copy(surface = c)
                    "primaryText" -> tokens.copy(primaryText = c)
                    "secondaryText" -> tokens.copy(secondaryText = c)
                    "accent" -> tokens.copy(accent = c)
                    "buttonColor" -> tokens.copy(buttonColor = c)
                    "navBackground" -> tokens.copy(navBackground = c)
                    "navActiveIndicator" -> tokens.copy(navActiveIndicator = c)
                    "borderDivider" -> tokens.copy(borderDivider = c)
                    "progressIndicator" -> tokens.copy(progressIndicator = c)
                    "interactiveControl" -> tokens.copy(interactiveControl = c)
                    else -> tokens
                }
                editingTokenKey = null
            },
            onDismiss = { editingTokenKey = null }
        )
    }
}
