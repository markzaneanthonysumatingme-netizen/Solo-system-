package com.example.ui.components

import android.graphics.BitmapFactory
import android.util.LruCache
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PhotoLibrary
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.model.UserProfileEntity
import com.example.ui.theme.AppColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private val AVATAR_TINTS = listOf(
    Color(0xFF2DD4BF), Color(0xFF38BDF8), Color(0xFF60A5FA), Color(0xFF818CF8),
    Color(0xFF34D399), Color(0xFFF59E0B), Color(0xFF94A3B8), Color(0xFFF43F5E)
)

/** Small in-memory LRU cache preventing repeated disk reads and UI-thread stalls. */
private object AvatarBitmapCache {
    private val cache = LruCache<String, ImageBitmap>(12)

    fun get(key: String): ImageBitmap? = cache.get(key)
    fun put(key: String, bitmap: ImageBitmap) {
        cache.put(key, bitmap)
    }
}

private fun decodeDownsampledBitmap(path: String, reqSizePx: Int): ImageBitmap? {
    val file = File(path)
    if (!file.exists()) return null
    val cacheKey = "${file.absolutePath}@${file.lastModified()}@$reqSizePx"
    AvatarBitmapCache.get(cacheKey)?.let { return it }

    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    var sampleSize = 1
    val safeReq = reqSizePx.coerceAtLeast(64)
    while (bounds.outWidth / (sampleSize * 2) >= safeReq &&
        bounds.outHeight / (sampleSize * 2) >= safeReq
    ) {
        sampleSize *= 2
    }

    val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    val decoded = runCatching { BitmapFactory.decodeFile(file.absolutePath, decodeOpts)?.asImageBitmap() }.getOrNull()
    if (decoded != null) {
        AvatarBitmapCache.put(cacheKey, decoded)
    }
    return decoded
}

@Composable
fun UserAvatar(
    profile: UserProfileEntity,
    size: Dp = 44.dp,
    showEditBadge: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val reqSizePx = with(LocalDensity.current) { size.roundToPx() }
    val path = profile.customAvatarPath
    val customBitmap by produceState<ImageBitmap?>(initialValue = null, path, reqSizePx) {
        value = if (path.isBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) { decodeDownsampledBitmap(path, reqSizePx) }
        }
    }
    val initial = profile.name.trim().firstOrNull()?.uppercase() ?: "U"
    val tint = AVATAR_TINTS[profile.avatarIndex.coerceIn(0, AVATAR_TINTS.lastIndex)]
    val ringColor = if (AppColors.isDark) Color.White.copy(alpha = 0.22f) else AppColors.borderSubtle

    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .border(BorderStroke(1.dp, ringColor), CircleShape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        if (customBitmap != null) {
            Image(
                bitmap = customBitmap!!,
                contentDescription = "Profile photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(CircleShape)
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(tint.copy(alpha = if (AppColors.isDark) 0.18f else 0.20f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initial,
                    style = if (size >= 56.dp) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = tint
                )
            }
        }
        if (showEditBadge) {
            Surface(
                color = AppColors.buttonColor,
                shape = CircleShape,
                border = BorderStroke(1.dp, if (AppColors.isDark) Color.Black.copy(alpha = 0.45f) else Color.White),
                modifier = Modifier
                    .size(22.dp)
                    .align(Alignment.BottomEnd)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Rounded.Edit,
                        contentDescription = "Change avatar",
                        tint = AppColors.onButton,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun AvatarPickerDialog(
    profile: UserProfileEntity,
    onDismiss: () -> Unit,
    onPickFromGallery: () -> Unit,
    onSelectPreset: (Int) -> Unit,
    onRemoveCustomPhoto: () -> Unit
) {
    val initial = profile.name.trim().firstOrNull()?.uppercase() ?: "U"
    Dialog(onDismissRequest = onDismiss) {
        GlassDialogSurface {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("Profile Picture", style = MaterialTheme.typography.titleLarge, color = AppColors.textPrimary)
                Button(
                    onClick = onPickFromGallery,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.buttonColor, contentColor = AppColors.onButton),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Choose Photo")
                }
                Text("Or pick a color avatar", style = MaterialTheme.typography.labelLarge, color = AppColors.textSecondary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    AVATAR_TINTS.take(4).forEachIndexed { idx, color ->
                        val selected = profile.customAvatarPath.isBlank() && profile.avatarIndex == idx
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(color.copy(alpha = if (selected) 0.30f else 0.16f))
                                .border(
                                    width = if (selected) 1.5.dp else 0.8.dp,
                                    color = if (selected) color else Color.White.copy(alpha = 0.14f),
                                    shape = CircleShape
                                )
                                .clickable { onSelectPreset(idx) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(initial, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = color)
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    AVATAR_TINTS.drop(4).forEachIndexed { offset, color ->
                        val idx = offset + 4
                        val selected = profile.customAvatarPath.isBlank() && profile.avatarIndex == idx
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(color.copy(alpha = if (selected) 0.30f else 0.16f))
                                .border(
                                    width = if (selected) 1.5.dp else 0.8.dp,
                                    color = if (selected) color else Color.White.copy(alpha = 0.14f),
                                    shape = CircleShape
                                )
                                .clickable { onSelectPreset(idx) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(initial, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = color)
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    if (profile.customAvatarPath.isNotBlank()) {
                        TextButton(onClick = onRemoveCustomPhoto, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text("Remove Photo", color = AppColors.danger)
                        }
                    }
                    OutlinedButton(onClick = onDismiss, shape = RoundedCornerShape(50), modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Done", color = AppColors.textPrimary)
                    }
                }
            }
        }
    }
}
