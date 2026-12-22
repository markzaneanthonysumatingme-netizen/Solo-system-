package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.GlassSurfaceStyle
import com.example.ui.theme.SoloColors
import com.example.ui.theme.SoloThemeStyle
import com.example.ui.theme.buildSoloPalette

@Composable
fun ThemeSwatchGrid(
    selectedTheme: SoloThemeStyle,
    onSelectTheme: (SoloThemeStyle) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = SoloColors
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SoloThemeStyle.entries.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                pair.forEach { style ->
                    val preview = buildSoloPalette(style, palette.glassStyle)
                    val isSelected = selectedTheme == style
                    val shape = RoundedCornerShape(16.dp)
                    Surface(
                        color = if (isSelected) palette.primarySoft else palette.innerTileBg,
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) palette.primary else palette.borderSubtle
                        ),
                        shape = shape,
                        modifier = Modifier
                            .weight(1f)
                            .clip(shape)
                            .clickable { onSelectTheme(style) }
                            .testTag("theme_option_${style.name.lowercase()}")
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Live mini gradient preview card
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(42.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(preview.bgTop, preview.bgMid, preview.orbTop.copy(alpha = 0.55f))
                                        )
                                    )
                                    .border(
                                        width = 0.75.dp,
                                        color = if (preview.isDark) Color.White.copy(alpha = 0.18f)
                                        else Color.Black.copy(alpha = 0.10f),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.align(Alignment.CenterStart),
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(preview.primary)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(preview.secondary)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(preview.tertiary)
                                    )
                                }
                                if (isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.CenterEnd)
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(preview.primary),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "Selected theme",
                                            tint = preview.onPrimary,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                            Column {
                                Text(
                                    text = style.displayName,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isSelected) palette.primary else palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = style.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted,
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
}

@Composable
fun GlassStyleSelector(
    selectedGlass: GlassSurfaceStyle,
    onSelectGlass: (GlassSurfaceStyle) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = SoloColors
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        GlassSurfaceStyle.entries.forEach { style ->
            val selected = selectedGlass == style
            Surface(
                onClick = { onSelectGlass(style) },
                color = if (selected) palette.primarySoft else palette.innerTileBg,
                border = BorderStroke(
                    width = if (selected) 1.5.dp else 1.dp,
                    color = if (selected) palette.primary else palette.borderSubtle
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .testTag("glass_option_${style.name.lowercase()}")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = style.displayName,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) palette.primary else palette.textPrimary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun ThemePickerDialog(
    selectedTheme: SoloThemeStyle,
    selectedGlass: GlassSurfaceStyle,
    onSelectTheme: (SoloThemeStyle) -> Unit,
    onSelectGlass: (GlassSurfaceStyle) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = SoloColors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.dialogBg,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = "Theme Style",
                style = MaterialTheme.typography.headlineMedium,
                color = palette.textPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Color Palette",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary
                )
                ThemeSwatchGrid(
                    selectedTheme = selectedTheme,
                    onSelectTheme = onSelectTheme
                )
                Text(
                    text = "Glass Surface",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary
                )
                GlassStyleSelector(
                    selectedGlass = selectedGlass,
                    onSelectGlass = onSelectGlass
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.height(48.dp)
            ) {
                Text(
                    text = "Done",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.primary
                )
            }
        }
    )
}
