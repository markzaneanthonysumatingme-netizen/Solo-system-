package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.PlayerProfileEntity
import com.example.ui.theme.SoloColors
import com.example.util.AvatarStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun auraAccentColor(equippedAuraId: String?, fallback: Color = SoloColors.primary): Color {
    return when (equippedAuraId) {
        "aura_violet" -> Color(0xFFC084FC)
        "aura_gold" -> Color(0xFFFBBF24)
        "aura_cyan" -> Color(0xFF38BDF8)
        else -> fallback
    }
}

@Composable
fun PlayerAvatar(
    player: PlayerProfileEntity,
    size: Dp = 64.dp,
    modifier: Modifier = Modifier,
    showEditBadge: Boolean = false,
    ringColor: Color = SoloColors.primary,
    onClick: (() -> Unit)? = null
) {
    val palette = SoloColors

    // Decode custom avatar bitmap asynchronously off the main thread to keep UI silky smooth
    val customBitmap by produceState<ImageBitmap?>(
        initialValue = null,
        key1 = player.customAvatarPath
    ) {
        value = if (player.customAvatarPath.isBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                AvatarStorage.loadBitmap(player.customAvatarPath)?.asImageBitmap()
            }
        }
    }

    val containerModifier = if (onClick != null) {
        modifier
            .size(size)
            .clickable(onClick = onClick)
    } else {
        modifier.size(size)
    }

    Box(modifier = containerModifier, contentAlignment = Alignment.Center) {
        val avatarBoxModifier = Modifier
            .fillMaxSize()
            .clip(CircleShape)
            .border(2.dp, ringColor.copy(alpha = 0.9f), CircleShape)

        when {
            customBitmap != null -> {
                Image(
                    bitmap = customBitmap!!,
                    contentDescription = "Player profile picture",
                    contentScale = ContentScale.Crop,
                    modifier = avatarBoxModifier
                )
            }
            player.avatarIndex == 1 -> {
                PresetOrbAvatar(
                    initial = player.name.firstOrNull()?.uppercase() ?: "S",
                    gradient = listOf(Color(0xFF38BDF8), Color(0xFF3B82F6)),
                    modifier = avatarBoxModifier
                )
            }
            player.avatarIndex == 2 -> {
                PresetOrbAvatar(
                    initial = player.name.firstOrNull()?.uppercase() ?: "S",
                    gradient = listOf(Color(0xFFA78BFA), Color(0xFF4F46E5)),
                    modifier = avatarBoxModifier
                )
            }
            player.avatarIndex == 3 -> {
                PresetOrbAvatar(
                    initial = player.name.firstOrNull()?.uppercase() ?: "S",
                    gradient = listOf(Color(0xFFFCD34D), Color(0xFFF97316)),
                    modifier = avatarBoxModifier
                )
            }
            else -> {
                Image(
                    painter = painterResource(id = R.drawable.img_player_avatar),
                    contentDescription = "Default player avatar",
                    contentScale = ContentScale.Crop,
                    modifier = avatarBoxModifier
                )
            }
        }

        if (showEditBadge) {
            Surface(
                color = palette.dialogBg,
                border = BorderStroke(1.5.dp, ringColor),
                shape = CircleShape,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(24.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.CameraAlt,
                        contentDescription = "Change profile picture",
                        tint = ringColor,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PresetOrbAvatar(
    initial: String,
    gradient: List<Color>,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.background(Brush.linearGradient(gradient)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initial,
            style = MaterialTheme.typography.headlineLarge,
            color = Color(0xFF060912)
        )
    }
}

@Composable
fun AvatarPickerDialog(
    player: PlayerProfileEntity,
    equippedAuraId: String? = null,
    onDismiss: () -> Unit,
    onPickFromGallery: () -> Unit,
    onSelectPreset: (Int) -> Unit,
    onRemoveCustomPhoto: () -> Unit
) {
    val palette = SoloColors
    val ringColor = auraAccentColor(equippedAuraId, palette.primary)
    val presets = listOf(
        0 to "Hunter",
        1 to "Sky",
        2 to "Violet",
        3 to "Gold"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.dialogBg,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = "Profile Picture",
                style = MaterialTheme.typography.headlineMedium,
                color = palette.textPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                PlayerAvatar(
                    player = player,
                    size = 96.dp,
                    ringColor = ringColor
                )

                Button(
                    onClick = onPickFromGallery,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primary,
                        contentColor = palette.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("pick_gallery_avatar_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhotoLibrary,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Choose from Gallery",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Presets",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        presets.forEach { (idx, label) ->
                            val isSelected = player.customAvatarPath.isBlank() && player.avatarIndex == idx
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onSelectPreset(idx) }
                                    .padding(4.dp)
                                    .testTag("avatar_preset_$idx")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    PlayerAvatar(
                                        player = player.copy(avatarIndex = idx, customAvatarPath = ""),
                                        size = 52.dp,
                                        ringColor = if (isSelected) palette.primary else palette.borderSubtle
                                    )
                                    if (isSelected) {
                                        Box(
                                            modifier = Modifier
                                                .size(52.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.42f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = "Selected preset",
                                                tint = Color.White,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) palette.primary else palette.textSecondary
                                )
                            }
                        }
                    }
                }

                if (player.customAvatarPath.isNotBlank()) {
                    OutlinedButton(
                        onClick = onRemoveCustomPhoto,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, palette.danger.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("remove_custom_avatar_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = palette.danger,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Remove Custom Photo",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.danger
                        )
                    }
                }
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
