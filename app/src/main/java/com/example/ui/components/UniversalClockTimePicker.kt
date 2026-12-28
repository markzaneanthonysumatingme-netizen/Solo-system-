package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.repository.SoundInteractionType
import com.example.ui.theme.AppColors
import com.example.ui.theme.LocalReducedMotion
import com.example.util.DateTimeUtils
import com.example.util.SoundManager
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/** Global Compose local controlling whether System renders and edits times in 24-hour format. */
val LocalUse24HourFormat = staticCompositionLocalOf { false }

enum class ClockSelectionMode { HOUR, MINUTE }

/**
 * Pure geometry and conversion helpers for the circular analog clock dial.
 */
object ClockTimeMath {
    fun to12HourDisplay(hour24: Int): Int {
        val safe = hour24.coerceIn(0, 23)
        return when {
            safe == 0 -> 12
            safe > 12 -> safe - 12
            else -> safe
        }
    }

    fun isPm(hour24: Int): Boolean = hour24.coerceIn(0, 23) >= 12

    fun to24Hour(displayHour12: Int, isPm: Boolean): Int {
        val h = displayHour12.coerceIn(1, 12)
        return when {
            !isPm && h == 12 -> 0
            !isPm -> h
            isPm && h == 12 -> 12
            else -> h + 12
        }
    }

    /** Clock angle in degrees where 12 o'clock is 0° and angles increase clockwise. */
    fun angleForHour(hour24: Int): Float = ((hour24 % 12) * 30f)

    /** Clock angle in degrees where 00 minutes is 0° and angles increase clockwise. */
    fun angleForMinute(minute: Int): Float = ((minute.coerceIn(0, 59)) * 6f)

    /** Shortest continuous target angle from [current] to [desired] so the hand never whips 350°. */
    fun shortestAngleTarget(current: Float, desired: Float): Float {
        var delta = (desired - current) % 360f
        if (delta > 180f) delta -= 360f
        if (delta < -180f) delta += 360f
        return current + delta
    }

    /** Angle clockwise from 12 o'clock (0°..360°) for a touch offset relative to dial center. */
    fun touchToDegrees(dx: Float, dy: Float): Float {
        val rad = atan2(dy.toDouble(), dx.toDouble())
        var deg = Math.toDegrees(rad).toFloat() + 90f
        if (deg < 0f) deg += 360f
        return deg % 360f
    }

    /** Maps a dial touch to an hour (0..23). In 12h mode preserves AM/PM; in 24h mode uses inner/outer rings. */
    fun touchToHour24(
        dx: Float,
        dy: Float,
        outerRadius: Float,
        use24Hour: Boolean,
        currentIsPm: Boolean
    ): Int {
        val deg = touchToDegrees(dx, dy)
        val step = ((deg / 30f).roundToInt()) % 12 // 0..11
        return if (use24Hour) {
            val dist = hypot(dx, dy)
            val isInner = dist < outerRadius * 0.72f
            if (isInner) {
                if (step == 0) 0 else step + 12 // 00, 13..23
            } else {
                if (step == 0) 12 else step // 12, 1..11
            }
        } else {
            val h12 = if (step == 0) 12 else step
            to24Hour(h12, currentIsPm)
        }
    }

    /** Maps a dial touch to an exact minute (00..59). */
    fun touchToMinute(dx: Float, dy: Float): Int {
        val deg = touchToDegrees(dx, dy)
        return ((deg / 6f).roundToInt()) % 60
    }
}

/**
 * Reusable Android Material-style circular clock time picker modal wrapped in System's
 * frosted-glass surface with dimmed backdrop, dark/light theme support, 12h/24h support,
 * smooth animated clock hand, auto-advance hour → minute, and manual digital editing.
 */
@Composable
fun CircularClockTimePickerDialog(
    title: String = "Select Time",
    initialHour: Int,
    initialMinute: Int,
    use24Hour: Boolean = LocalUse24HourFormat.current,
    confirmLabel: String = "OK",
    onConfirm: (hour24: Int, minute: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val reducedMotion = LocalReducedMotion.current

    var hour24 by remember(initialHour) { mutableIntStateOf(initialHour.coerceIn(0, 23)) }
    var minute by remember(initialMinute) { mutableIntStateOf(initialMinute.coerceIn(0, 59)) }
    var mode by remember { mutableStateOf(ClockSelectionMode.HOUR) }
    var isKeyboardMode by remember { mutableStateOf(false) }

    var hourText by remember(initialHour, use24Hour) {
        mutableStateOf(
            if (use24Hour) hour24.toString().padStart(2, '0')
            else ClockTimeMath.to12HourDisplay(hour24).toString().padStart(2, '0')
        )
    }
    var minuteText by remember(initialMinute) {
        mutableStateOf(minute.toString().padStart(2, '0'))
    }
    var inputError by remember { mutableStateOf<String?>(null) }

    val isPm = ClockTimeMath.isPm(hour24)

    fun syncTextFromState() {
        hourText = if (use24Hour) hour24.toString().padStart(2, '0')
        else ClockTimeMath.to12HourDisplay(hour24).toString().padStart(2, '0')
        minuteText = minute.toString().padStart(2, '0')
        inputError = null
    }

    fun tryApplyManualText(): Boolean {
        val hRaw = hourText.trim().toIntOrNull()
        val mRaw = minuteText.trim().toIntOrNull()
        if (mRaw == null || mRaw !in 0..59) {
            inputError = "Enter minutes between 00 and 59"
            return false
        }
        if (use24Hour) {
            if (hRaw == null || hRaw !in 0..23) {
                inputError = "Enter hour between 00 and 23"
                return false
            }
            hour24 = hRaw
        } else {
            if (hRaw == null || hRaw !in 1..12) {
                inputError = "Enter hour between 1 and 12"
                return false
            }
            hour24 = ClockTimeMath.to24Hour(hRaw, isPm)
        }
        minute = mRaw
        inputError = null
        return true
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (AppColors.isDark) 0.62f else 0.42f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .padding(horizontal = 20.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            GlassDialogSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 368.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .testTag("clock_picker_dialog")
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Header row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelLarge,
                            color = AppColors.textSecondary,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (!use24Hour) {
                            Text(
                                text = "12-hour",
                                style = MaterialTheme.typography.labelSmall,
                                color = AppColors.textMuted
                            )
                        } else {
                            Text(
                                text = "24-hour",
                                style = MaterialTheme.typography.labelSmall,
                                color = AppColors.textMuted
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // Digital Time Display + AM/PM stacked selector
                    if (!isKeyboardMode) {
                        val displayHourStr = if (use24Hour) {
                            hour24.toString().padStart(2, '0')
                        } else {
                            ClockTimeMath.to12HourDisplay(hour24).toString().padStart(2, '0')
                        }
                        val displayMinStr = minute.toString().padStart(2, '0')

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            DigitalTimeTile(
                                text = displayHourStr,
                                selected = mode == ClockSelectionMode.HOUR,
                                contentDesc = "Select hour, currently $displayHourStr",
                                testTag = "clock_hour_display",
                                onClick = {
                                    mode = ClockSelectionMode.HOUR
                                    SoundManager.playInteraction(SoundInteractionType.CLOCK_TIME)
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                },
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = ":",
                                style = TextStyle(
                                    fontSize = 42.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = AppColors.textPrimary
                                ),
                                modifier = Modifier.padding(horizontal = 6.dp)
                            )
                            DigitalTimeTile(
                                text = displayMinStr,
                                selected = mode == ClockSelectionMode.MINUTE,
                                contentDesc = "Select minutes, currently $displayMinStr",
                                testTag = "clock_minute_display",
                                onClick = {
                                    mode = ClockSelectionMode.MINUTE
                                    SoundManager.playInteraction(SoundInteractionType.CLOCK_TIME)
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                },
                                modifier = Modifier.weight(1f)
                            )
                            if (!use24Hour) {
                                Spacer(Modifier.width(12.dp))
                                AmPmSelector(
                                    isPm = isPm,
                                    onSelectPm = { wantPm ->
                                        val h12 = ClockTimeMath.to12HourDisplay(hour24)
                                        hour24 = ClockTimeMath.to24Hour(h12, wantPm)
                                        syncTextFromState()
                                        SoundManager.playInteraction(SoundInteractionType.CLOCK_TIME)
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                )
                            }
                        }
                    } else {
                        // Manual Digital Input Mode
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                OutlinedTextField(
                                    value = hourText,
                                    onValueChange = { raw ->
                                        val cleaned = raw.filter(Char::isDigit).take(2)
                                        hourText = cleaned
                                        val parsed = cleaned.toIntOrNull()
                                        if (parsed != null) {
                                            if (use24Hour && parsed in 0..23) {
                                                hour24 = parsed
                                                inputError = null
                                            } else if (!use24Hour && parsed in 1..12) {
                                                hour24 = ClockTimeMath.to24Hour(parsed, isPm)
                                                inputError = null
                                            }
                                        }
                                    },
                                    singleLine = true,
                                    textStyle = TextStyle(
                                        fontSize = 32.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        textAlign = TextAlign.Center,
                                        color = AppColors.textPrimary,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    colors = glassOutlinedFieldColors(),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("clock_hour_input")
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = if (use24Hour) "Hour (0–23)" else "Hour (1–12)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AppColors.textMuted
                                )
                            }
                            Text(
                                text = ":",
                                style = TextStyle(fontSize = 36.sp, fontWeight = FontWeight.SemiBold, color = AppColors.textPrimary),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 14.dp)
                            )
                            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                OutlinedTextField(
                                    value = minuteText,
                                    onValueChange = { raw ->
                                        val cleaned = raw.filter(Char::isDigit).take(2)
                                        minuteText = cleaned
                                        val parsed = cleaned.toIntOrNull()
                                        if (parsed != null && parsed in 0..59) {
                                            minute = parsed
                                            inputError = null
                                        }
                                    },
                                    singleLine = true,
                                    textStyle = TextStyle(
                                        fontSize = 32.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        textAlign = TextAlign.Center,
                                        color = AppColors.textPrimary,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    colors = glassOutlinedFieldColors(),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("clock_minute_input")
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Minute (00–59)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AppColors.textMuted
                                )
                            }
                            if (!use24Hour) {
                                Spacer(Modifier.width(10.dp))
                                AmPmSelector(
                                    isPm = isPm,
                                    onSelectPm = { wantPm ->
                                        val h12 = hourText.toIntOrNull()?.takeIf { it in 1..12 }
                                            ?: ClockTimeMath.to12HourDisplay(hour24)
                                        hour24 = ClockTimeMath.to24Hour(h12, wantPm)
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                )
                            }
                        }
                        if (inputError != null) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = inputError!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = AppColors.danger
                            )
                        }
                    }

                    // Circular Analog Clock Dial
                    AnimatedContent(
                        targetState = isKeyboardMode,
                        transitionSpec = {
                            if (reducedMotion) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                            else fadeIn(tween(180)) togetherWith fadeOut(tween(130))
                        },
                        label = "clock_mode_container"
                    ) { keyboard ->
                        if (!keyboard) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Spacer(Modifier.height(14.dp))
                                CircularClockDial(
                                    mode = mode,
                                    hour24 = hour24,
                                    minute = minute,
                                    use24Hour = use24Hour,
                                    reducedMotion = reducedMotion,
                                    onSelectHour = { newHour ->
                                        if (newHour != hour24) {
                                            hour24 = newHour
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    },
                                    onHourSelectionFinished = {
                                        syncTextFromState()
                                        mode = ClockSelectionMode.MINUTE
                                    },
                                    onSelectMinute = { newMin ->
                                        if (newMin != minute) {
                                            minute = newMin
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    },
                                    onMinuteSelectionFinished = {
                                        syncTextFromState()
                                    }
                                )
                            }
                        } else {
                            Spacer(Modifier.height(12.dp))
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // Bottom Action Bar: Keyboard/Clock toggle + Cancel + OK
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(
                            onClick = {
                                if (isKeyboardMode) {
                                    if (!tryApplyManualText()) syncTextFromState()
                                } else {
                                    syncTextFromState()
                                }
                                isKeyboardMode = !isKeyboardMode
                                SoundManager.playInteraction(SoundInteractionType.SELECT_OPTION)
                            },
                            modifier = Modifier.testTag("clock_mode_toggle")
                        ) {
                            Icon(
                                imageVector = if (isKeyboardMode) Icons.Rounded.Schedule else Icons.Rounded.Keyboard,
                                contentDescription = if (isKeyboardMode) "Switch to clock dial" else "Switch to manual time input",
                                tint = AppColors.textSecondary
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(
                                onClick = {
                                    SoundManager.playInteraction(SoundInteractionType.DIALOG_CLOSE)
                                    onDismiss()
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("clock_cancel_button")
                            ) {
                                Text("Cancel", color = AppColors.textSecondary, fontWeight = FontWeight.Medium)
                            }
                            Spacer(Modifier.width(4.dp))
                            Button(
                                onClick = {
                                    if (isKeyboardMode) {
                                        if (!tryApplyManualText()) {
                                            SoundManager.playInteraction(SoundInteractionType.ERROR)
                                            return@Button
                                        }
                                    }
                                    SoundManager.playInteraction(SoundInteractionType.SAVE)
                                    onConfirm(hour24, minute)
                                },
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AppColors.buttonColor,
                                    contentColor = AppColors.onButton
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .widthIn(min = 76.dp)
                                    .testTag("clock_ok_button")
                            ) {
                                Text(confirmLabel, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DigitalTimeTile(
    text: String,
    selected: Boolean,
    contentDesc: String,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg by animateColorAsState(
        targetValue = if (selected) AppColors.primary.copy(alpha = if (AppColors.isDark) 0.28f else 0.18f)
        else AppColors.secondaryBg.copy(alpha = if (AppColors.isDark) 0.55f else 0.72f),
        animationSpec = tween(180),
        label = "digit_bg"
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) AppColors.primary else AppColors.textPrimary,
        animationSpec = tween(180),
        label = "digit_fg"
    )
    val borderColor = if (selected) AppColors.primary.copy(alpha = 0.65f) else AppColors.borderSubtle

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = bg,
        border = BorderStroke(if (selected) 1.5.dp else 0.8.dp, borderColor),
        modifier = modifier
            .height(68.dp)
            .semantics { contentDescription = contentDesc }
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = text,
                style = TextStyle(
                    fontSize = 40.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    fontFeatureSettings = "tnum",
                    color = textColor
                ),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun AmPmSelector(
    isPm: Boolean,
    onSelectPm: (Boolean) -> Unit
) {
    val borderShape = RoundedCornerShape(14.dp)
    Column(
        modifier = Modifier
            .width(56.dp)
            .clip(borderShape)
            .background(AppColors.secondaryBg.copy(alpha = if (AppColors.isDark) 0.55f else 0.70f)),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AmPmSegment(
            label = "AM",
            selected = !isPm,
            isTop = true,
            testTag = "clock_am_button",
            onClick = { onSelectPm(false) }
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(AppColors.borderSubtle)
        )
        AmPmSegment(
            label = "PM",
            selected = isPm,
            isTop = false,
            testTag = "clock_pm_button",
            onClick = { onSelectPm(true) }
        )
    }
}

@Composable
private fun AmPmSegment(
    label: String,
    selected: Boolean,
    isTop: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val bg by animateColorAsState(
        targetValue = if (selected) AppColors.primary.copy(alpha = if (AppColors.isDark) 0.28f else 0.18f)
        else Color.Transparent,
        animationSpec = tween(160),
        label = "ampm_bg_$label"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) AppColors.primary else AppColors.textSecondary,
        animationSpec = tween(160),
        label = "ampm_fg_$label"
    )
    val shape = if (isTop) RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp)
    else RoundedCornerShape(bottomStart = 14.dp, bottomEnd = 14.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .height(34.dp)
            .clip(shape)
            .background(bg)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = fg
        )
    }
}

@Composable
private fun CircularClockDial(
    mode: ClockSelectionMode,
    hour24: Int,
    minute: Int,
    use24Hour: Boolean,
    reducedMotion: Boolean,
    onSelectHour: (Int) -> Unit,
    onHourSelectionFinished: () -> Unit,
    onSelectMinute: (Int) -> Unit,
    onMinuteSelectionFinished: () -> Unit
) {
    val dialSize = 236.dp
    val density = LocalDensity.current
    val dialSizePx = with(density) { dialSize.toPx() }
    val centerPx = dialSizePx / 2f
    val outerNumberRadiusPx = dialSizePx * 0.39f
    val innerNumberRadiusPx = dialSizePx * 0.255f
    val selectorRadiusPx = with(density) { 21.dp.toPx() }

    val accent = AppColors.primary
    val onAccent = AppColors.onPrimary
    val dialBg = AppColors.secondaryBg.copy(alpha = if (AppColors.isDark) 0.52f else 0.78f)
    val dialRim = if (AppColors.isDark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.75f)
    val labelNormalColor = AppColors.textPrimary

    var isDragging by remember { mutableStateOf(false) }

    val desiredAngle = when (mode) {
        ClockSelectionMode.HOUR -> ClockTimeMath.angleForHour(hour24)
        ClockSelectionMode.MINUTE -> ClockTimeMath.angleForMinute(minute)
    }
    var continuousAngle by remember { mutableFloatStateOf(desiredAngle) }
    LaunchedEffect(desiredAngle) {
        continuousAngle = ClockTimeMath.shortestAngleTarget(continuousAngle, desiredAngle)
    }

    val animatedAngle by animateFloatAsState(
        targetValue = continuousAngle,
        animationSpec = if (isDragging || reducedMotion) tween(0) else tween(260, easing = FastOutSlowInEasing),
        label = "clock_hand_angle"
    )

    val isInnerRing24 = mode == ClockSelectionMode.HOUR && use24Hour && (hour24 == 0 || hour24 >= 13)
    val targetHandRadius = if (isInnerRing24) innerNumberRadiusPx else outerNumberRadiusPx
    val animatedHandRadius by animateFloatAsState(
        targetValue = targetHandRadius,
        animationSpec = if (isDragging || reducedMotion) tween(0) else tween(240, easing = FastOutSlowInEasing),
        label = "clock_hand_radius"
    )

    val isExactTickSelected = mode == ClockSelectionMode.HOUR || (minute % 5 == 0)

    fun handlePointer(offset: Offset) {
        val dx = offset.x - centerPx
        val dy = offset.y - centerPx
        if (mode == ClockSelectionMode.HOUR) {
            onSelectHour(
                ClockTimeMath.touchToHour24(
                    dx = dx,
                    dy = dy,
                    outerRadius = outerNumberRadiusPx,
                    use24Hour = use24Hour,
                    currentIsPm = ClockTimeMath.isPm(hour24)
                )
            )
        } else {
            onSelectMinute(ClockTimeMath.touchToMinute(dx, dy))
        }
    }

    Box(
        modifier = Modifier
            .size(dialSize)
            .pointerInput(mode, use24Hour, hour24, minute) {
                detectTapGestures { pos ->
                    handlePointer(pos)
                    if (mode == ClockSelectionMode.HOUR) onHourSelectionFinished()
                    else onMinuteSelectionFinished()
                }
            }
            .pointerInput(mode, use24Hour) {
                detectDragGestures(
                    onDragStart = { start ->
                        isDragging = true
                        handlePointer(start)
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        handlePointer(change.position)
                    },
                    onDragEnd = {
                        isDragging = false
                        if (mode == ClockSelectionMode.HOUR) onHourSelectionFinished()
                        else onMinuteSelectionFinished()
                    },
                    onDragCancel = {
                        isDragging = false
                    }
                )
            }
            .testTag("clock_dial_surface"),
        contentAlignment = Alignment.Center
    ) {
        // Dial background, rim, animated hand, selector bubble, center pivot
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val dialR = size.minDimension / 2f

            drawCircle(color = dialBg, radius = dialR, center = c)
            drawCircle(
                color = dialRim,
                radius = dialR - 1f,
                center = c,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5f)
            )

            // Subtle tick marks around outer edge in minute mode
            if (mode == ClockSelectionMode.MINUTE) {
                for (m in 0 until 60) {
                    if (m % 5 == 0) continue
                    val rad = Math.toRadians((m * 6 - 90).toDouble())
                    val tickOuter = dialR - 8f
                    val tickInner = dialR - 13f
                    drawLine(
                        color = labelNormalColor.copy(alpha = 0.14f),
                        start = Offset(c.x + (cos(rad) * tickInner).toFloat(), c.y + (sin(rad) * tickInner).toFloat()),
                        end = Offset(c.x + (cos(rad) * tickOuter).toFloat(), c.y + (sin(rad) * tickOuter).toFloat()),
                        strokeWidth = 1.5f,
                        cap = StrokeCap.Round
                    )
                }
            }

            // Animated hand
            val rad = Math.toRadians((animatedAngle - 90f).toDouble())
            val tipX = c.x + (cos(rad) * animatedHandRadius).toFloat()
            val tipY = c.y + (sin(rad) * animatedHandRadius).toFloat()
            val tip = Offset(tipX, tipY)

            drawLine(
                color = accent,
                start = c,
                end = tip,
                strokeWidth = 2.4.dp.toPx(),
                cap = StrokeCap.Round
            )
            // Selector circle highlight
            drawCircle(color = accent, radius = selectorRadiusPx, center = tip)
            // Small dot inside selector for intermediate minutes (non-multiples of 5)
            if (!isExactTickSelected) {
                drawCircle(color = onAccent, radius = 3.dp.toPx(), center = tip)
            }
            // Center pivot
            drawCircle(color = accent, radius = 4.dp.toPx(), center = c)
        }

        // Smooth animated number ring switching between Hours and Minutes
        AnimatedContent(
            targetState = mode,
            transitionSpec = {
                if (reducedMotion) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                else (fadeIn(tween(200)) + scaleIn(tween(200), initialScale = 0.92f)) togetherWith
                    (fadeOut(tween(150)) + scaleOut(tween(150), targetScale = 1.06f))
            },
            label = "clock_numbers_transition"
        ) { activeMode ->
            Box(modifier = Modifier.fillMaxSize()) {
                when (activeMode) {
                    ClockSelectionMode.HOUR -> {
                        val outerHours = listOf(12, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11)
                        val selectedOuter = if (use24Hour) {
                            if (hour24 in 1..12) hour24 else -1
                        } else {
                            ClockTimeMath.to12HourDisplay(hour24)
                        }
                        outerHours.forEachIndexed { idx, value ->
                            val rad = (idx * 30.0 - 90.0) * PI / 180.0
                            val ox = (cos(rad) * outerNumberRadiusPx).roundToInt()
                            val oy = (sin(rad) * outerNumberRadiusPx).roundToInt()
                            val isSelected = value == selectedOuter
                            Box(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .offset { IntOffset(ox, oy) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = value.toString(),
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) onAccent else labelNormalColor
                                )
                            }
                        }
                        if (use24Hour) {
                            val innerHours = listOf(0, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 23)
                            innerHours.forEachIndexed { idx, value ->
                                val rad = (idx * 30.0 - 90.0) * PI / 180.0
                                val ox = (cos(rad) * innerNumberRadiusPx).roundToInt()
                                val oy = (sin(rad) * innerNumberRadiusPx).roundToInt()
                                val isSelected = value == hour24
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .offset { IntOffset(ox, oy) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = value.toString().padStart(2, '0'),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isSelected) onAccent else AppColors.textSecondary
                                    )
                                }
                            }
                        }
                    }
                    ClockSelectionMode.MINUTE -> {
                        for (idx in 0 until 12) {
                            val value = idx * 5
                            val rad = (idx * 30.0 - 90.0) * PI / 180.0
                            val ox = (cos(rad) * outerNumberRadiusPx).roundToInt()
                            val oy = (sin(rad) * outerNumberRadiusPx).roundToInt()
                            val isSelected = value == minute
                            Box(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .offset { IntOffset(ox, oy) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = value.toString().padStart(2, '0'),
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) onAccent else labelNormalColor
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Reusable single-time selector row used across Alarms, Countdowns, Habits, Tasks,
 * Focus scheduling, Notification reminders, and Workout reminders.
 */
@Composable
fun TimeSelectorField(
    label: String,
    hour: Int,
    minute: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    use24Hour: Boolean = LocalUse24HourFormat.current,
    testTag: String? = null
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = glassFillColor(baseColor = AppColors.secondaryBg),
        border = BorderStroke(0.9.dp, AppColors.borderSubtle),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = AppColors.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppColors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = DateTimeUtils.formatTime(hour, minute, use24Hour),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = AppColors.textPrimary
            )
        }
    }
}

/**
 * Reusable Start / End selector pair for features requiring a time range
 * (Calendar events, Planner schedules, Sleep schedules, Quiet hours, Auto theme schedule).
 */
@Composable
fun TimeRangeSelectorRow(
    startLabel: String = "Start",
    startHour: Int,
    startMinute: Int,
    onPickStart: () -> Unit,
    endLabel: String = "End",
    endHour: Int,
    endMinute: Int,
    onPickEnd: () -> Unit,
    modifier: Modifier = Modifier,
    use24Hour: Boolean = LocalUse24HourFormat.current,
    startTestTag: String? = null,
    endTestTag: String? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        TimeRangeChip(
            label = startLabel,
            hour = startHour,
            minute = startMinute,
            use24Hour = use24Hour,
            onClick = onPickStart,
            modifier = Modifier
                .weight(1f)
                .then(if (startTestTag != null) Modifier.testTag(startTestTag) else Modifier)
        )
        TimeRangeChip(
            label = endLabel,
            hour = endHour,
            minute = endMinute,
            use24Hour = use24Hour,
            onClick = onPickEnd,
            modifier = Modifier
                .weight(1f)
                .then(if (endTestTag != null) Modifier.testTag(endTestTag) else Modifier)
        )
    }
}

@Composable
private fun TimeRangeChip(
    label: String,
    hour: Int,
    minute: Int,
    use24Hour: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = glassFillColor(baseColor = AppColors.secondaryBg),
        border = BorderStroke(0.9.dp, AppColors.borderSubtle),
        modifier = modifier.heightIn(min = 56.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = AppColors.primary,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = AppColors.textMuted,
                    maxLines = 1
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = DateTimeUtils.formatTime(hour, minute, use24Hour),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = AppColors.textPrimary,
                maxLines = 1
            )
        }
    }
}
