package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class SoloThemeStyle(
    val displayName: String,
    val subtitle: String,
    val isDark: Boolean
) {
    MIDNIGHT_GLASS("Midnight Glass", "Deep navy & sky cyan", true),
    FROST_LIGHT("Frost Light", "Clean airy daylight glass", false),
    SHADOW_VIOLET("Shadow Violet", "Obsidian plum & ultraviolet", true),
    MONARCH_GOLD("Monarch Gold", "Warm charcoal & solar gold", true),
    EMERALD_ZEN("Emerald Zen", "Calm forest & mint teal", true),
    CRIMSON_PULSE("Crimson Pulse", "Smoked slate & coral glow", true);

    companion object {
        fun fromName(name: String): SoloThemeStyle =
            entries.firstOrNull { it.name == name } ?: MIDNIGHT_GLASS
    }
}

enum class GlassSurfaceStyle(
    val displayName: String,
    val description: String
) {
    FROSTED("Frosted", "Balanced glass sheen"),
    CLEAR("Clear", "Airy translucent rim"),
    SOLID("Solid", "Crisp high contrast");

    companion object {
        fun fromName(name: String): GlassSurfaceStyle =
            entries.firstOrNull { it.name == name } ?: FROSTED
    }
}

@Immutable
data class SoloPalette(
    val style: SoloThemeStyle,
    val glassStyle: GlassSurfaceStyle,
    val isDark: Boolean,
    val bgTop: Color,
    val bgMid: Color,
    val bgBottom: Color,
    val orbTop: Color,
    val orbMid: Color,
    val orbBottom: Color,
    val primary: Color,
    val onPrimary: Color,
    val primarySoft: Color,
    val secondary: Color,
    val tertiary: Color,
    val success: Color,
    val danger: Color,
    val warning: Color,
    val panelBg: Color,
    val panelBgElevated: Color,
    val dialogBg: Color,
    val dockBg: Color,
    val sheenTop: Color,
    val sheenMid: Color,
    val borderLight: Color,
    val borderSubtle: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val chipUnselectedBg: Color,
    val trackBg: Color,
    val heroScrimBottom: Color,
    val overlayScrim: Color,
    val chartGrid: Color,
    val innerTileBg: Color
) {
    val surface: Color get() = panelBg
    val surfaceAlt: Color get() = innerTileBg
}

private fun baseDarkPalette(
    style: SoloThemeStyle,
    glassStyle: GlassSurfaceStyle,
    bgTop: Color,
    bgMid: Color,
    bgBottom: Color,
    orbTop: Color,
    orbMid: Color,
    orbBottom: Color,
    primary: Color,
    secondary: Color,
    tertiary: Color,
    panelBase: Color,
    dockBase: Color,
    dialogBase: Color,
    onPrimary: Color = Color(0xFF060912)
): SoloPalette {
    val panelAlpha = when (glassStyle) {
        GlassSurfaceStyle.FROSTED -> 0.92f
        GlassSurfaceStyle.CLEAR -> 0.72f
        GlassSurfaceStyle.SOLID -> 1.0f
    }
    val elevatedAlpha = when (glassStyle) {
        GlassSurfaceStyle.FROSTED -> 0.96f
        GlassSurfaceStyle.CLEAR -> 0.82f
        GlassSurfaceStyle.SOLID -> 1.0f
    }
    val sheenTopAlpha = when (glassStyle) {
        GlassSurfaceStyle.FROSTED -> 0.03f
        GlassSurfaceStyle.CLEAR -> 0.05f
        GlassSurfaceStyle.SOLID -> 0.0f
    }
    val borderAlpha = when (glassStyle) {
        GlassSurfaceStyle.FROSTED -> 0.10f
        GlassSurfaceStyle.CLEAR -> 0.14f
        GlassSurfaceStyle.SOLID -> 0.08f
    }
    return SoloPalette(
        style = style,
        glassStyle = glassStyle,
        isDark = true,
        bgTop = bgTop,
        bgMid = bgMid,
        bgBottom = bgBottom,
        orbTop = orbTop,
        orbMid = orbMid,
        orbBottom = orbBottom,
        primary = primary,
        onPrimary = onPrimary,
        primarySoft = primary.copy(alpha = 0.14f),
        secondary = secondary,
        tertiary = tertiary,
        success = Color(0xFF22C55E),
        danger = Color(0xFFEF4444),
        warning = Color(0xFFF59E0B),
        panelBg = panelBase.copy(alpha = panelAlpha),
        panelBgElevated = panelBase.copy(alpha = elevatedAlpha),
        dialogBg = dialogBase,
        dockBg = dockBase.copy(alpha = if (glassStyle == GlassSurfaceStyle.SOLID) 1f else 0.96f),
        sheenTop = Color.White.copy(alpha = sheenTopAlpha),
        sheenMid = Color.White.copy(alpha = sheenTopAlpha * 0.3f),
        borderLight = Color.White.copy(alpha = borderAlpha),
        borderSubtle = Color(0xFF1F2633),
        textPrimary = Color(0xFFFFFFFF),
        textSecondary = Color(0xFF9AA4B2),
        textMuted = Color(0xFF6B7280),
        chipUnselectedBg = Color(0xFF151B27),
        trackBg = Color(0xFF1D2432),
        heroScrimBottom = bgMid.copy(alpha = 0.94f),
        overlayScrim = Color.Black.copy(alpha = 0.72f),
        chartGrid = Color(0xFF1F2633),
        innerTileBg = Color(0xFF0D1118)
    )
}

fun buildSoloPalette(
    style: SoloThemeStyle,
    glassStyle: GlassSurfaceStyle = GlassSurfaceStyle.FROSTED
): SoloPalette {
    return when (style) {
        SoloThemeStyle.MIDNIGHT_GLASS -> baseDarkPalette(
            style = style,
            glassStyle = glassStyle,
            bgTop = Color(0xFF080A0F),
            bgMid = Color(0xFF0D1118),
            bgBottom = Color(0xFF080A0F),
            orbTop = Color(0xFF438BFF),
            orbMid = Color(0xFF8B7CFF),
            orbBottom = Color(0xFF438BFF),
            primary = Color(0xFF438BFF),
            secondary = Color(0xFF8B7CFF),
            tertiary = Color(0xFFF59E0B),
            panelBase = Color(0xFF121722),
            dockBase = Color(0xFF0D1118),
            dialogBase = Color(0xFF121722),
            onPrimary = Color(0xFFFFFFFF)
        )

        SoloThemeStyle.FROST_LIGHT -> {
            val panelAlpha = when (glassStyle) {
                GlassSurfaceStyle.FROSTED -> 0.78f
                GlassSurfaceStyle.CLEAR -> 0.56f
                GlassSurfaceStyle.SOLID -> 0.98f
            }
            val borderAlpha = when (glassStyle) {
                GlassSurfaceStyle.FROSTED -> 0.85f
                GlassSurfaceStyle.CLEAR -> 0.95f
                GlassSurfaceStyle.SOLID -> 0.18f
            }
            SoloPalette(
                style = style,
                glassStyle = glassStyle,
                isDark = false,
                bgTop = Color(0xFFF0F6FF),
                bgMid = Color(0xFFE7EFFA),
                bgBottom = Color(0xFFF7FAFC),
                orbTop = Color(0xFF60A5FA),
                orbMid = Color(0xFFC4B5FD),
                orbBottom = Color(0xFF67E8F9),
                primary = Color(0xFF0284C7),
                onPrimary = Color.White,
                primarySoft = Color(0xFF0284C7).copy(alpha = 0.13f),
                secondary = Color(0xFF7C3AED),
                tertiary = Color(0xFFD97706),
                success = Color(0xFF059669),
                danger = Color(0xFFE11D48),
                warning = Color(0xFFD97706),
                panelBg = Color.White.copy(alpha = panelAlpha),
                panelBgElevated = Color.White.copy(alpha = (panelAlpha + 0.12f).coerceAtMost(0.98f)),
                dialogBg = Color(0xFFF8FAFC),
                dockBg = Color.White.copy(alpha = if (glassStyle == GlassSurfaceStyle.SOLID) 0.98f else 0.86f),
                sheenTop = Color.White.copy(alpha = 0.55f),
                sheenMid = Color.White.copy(alpha = 0.18f),
                borderLight = if (glassStyle == GlassSurfaceStyle.SOLID) Color(0xFF0F172A).copy(alpha = 0.12f)
                else Color.White.copy(alpha = borderAlpha),
                borderSubtle = Color(0xFF0F172A).copy(alpha = 0.10f),
                textPrimary = Color(0xFF0F172A),
                textSecondary = Color(0xFF334155),
                textMuted = Color(0xFF64748B),
                chipUnselectedBg = Color(0xFF0F172A).copy(alpha = 0.05f),
                trackBg = Color(0xFF0F172A).copy(alpha = 0.10f),
                heroScrimBottom = Color(0xF00B1730),
                overlayScrim = Color(0xFF0F172A).copy(alpha = 0.52f),
                chartGrid = Color(0xFF0F172A).copy(alpha = 0.09f),
                innerTileBg = Color(0xFF0F172A).copy(alpha = 0.045f)
            )
        }

        SoloThemeStyle.SHADOW_VIOLET -> baseDarkPalette(
            style = style,
            glassStyle = glassStyle,
            bgTop = Color(0xFF100820),
            bgMid = Color(0xFF150C2B),
            bgBottom = Color(0xFF07040F),
            orbTop = Color(0xFF8B5CF6),
            orbMid = Color(0xFF6366F1),
            orbBottom = Color(0xFFD946EF),
            primary = Color(0xFFC084FC),
            secondary = Color(0xFF818CF8),
            tertiary = Color(0xFFF472B6),
            panelBase = Color(0xFF1E1338),
            dockBase = Color(0xFF180F2E),
            dialogBase = Color(0xFF170F2B)
        )

        SoloThemeStyle.MONARCH_GOLD -> baseDarkPalette(
            style = style,
            glassStyle = glassStyle,
            bgTop = Color(0xFF14110B),
            bgMid = Color(0xFF1C160E),
            bgBottom = Color(0xFF0B0906),
            orbTop = Color(0xFFF59E0B),
            orbMid = Color(0xFFD97706),
            orbBottom = Color(0xFFFB923C),
            primary = Color(0xFFFBBF24),
            secondary = Color(0xFFFB923C),
            tertiary = Color(0xFF38BDF8),
            panelBase = Color(0xFF261E14),
            dockBase = Color(0xFF1F1810),
            dialogBase = Color(0xFF1D1710)
        )

        SoloThemeStyle.EMERALD_ZEN -> baseDarkPalette(
            style = style,
            glassStyle = glassStyle,
            bgTop = Color(0xFF061513),
            bgMid = Color(0xFF091F1C),
            bgBottom = Color(0xFF040D0B),
            orbTop = Color(0xFF10B981),
            orbMid = Color(0xFF14B8A6),
            orbBottom = Color(0xFF38BDF8),
            primary = Color(0xFF34D399),
            secondary = Color(0xFF2DD4BF),
            tertiary = Color(0xFFFCD34D),
            panelBase = Color(0xFF0E2925),
            dockBase = Color(0xFF0B221E),
            dialogBase = Color(0xFF0B201C)
        )

        SoloThemeStyle.CRIMSON_PULSE -> baseDarkPalette(
            style = style,
            glassStyle = glassStyle,
            bgTop = Color(0xFF160A0F),
            bgMid = Color(0xFF200E16),
            bgBottom = Color(0xFF0B0508),
            orbTop = Color(0xFFF43F5E),
            orbMid = Color(0xFFA855F7),
            orbBottom = Color(0xFFFB923C),
            primary = Color(0xFFFB7185),
            secondary = Color(0xFFC084FC),
            tertiary = Color(0xFFFBBF24),
            panelBase = Color(0xFF2B141E),
            dockBase = Color(0xFF231018),
            dialogBase = Color(0xFF210F17)
        )
    }
}

val LocalSoloPalette = staticCompositionLocalOf {
    buildSoloPalette(SoloThemeStyle.MIDNIGHT_GLASS, GlassSurfaceStyle.FROSTED)
}

val SoloColors: SoloPalette
    @Composable
    @ReadOnlyComposable
    get() = LocalSoloPalette.current

private val GlassShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SoloSystemTheme(
    themeStyle: SoloThemeStyle = SoloThemeStyle.MIDNIGHT_GLASS,
    glassStyle: GlassSurfaceStyle = GlassSurfaceStyle.FROSTED,
    content: @Composable () -> Unit
) {
    val palette = buildSoloPalette(themeStyle, glassStyle)

    val colorScheme = if (palette.isDark) {
        darkColorScheme(
            primary = palette.primary,
            onPrimary = palette.onPrimary,
            primaryContainer = palette.primarySoft,
            onPrimaryContainer = palette.primary,
            secondary = palette.secondary,
            onSecondary = palette.onPrimary,
            secondaryContainer = palette.secondary.copy(alpha = 0.2f),
            onSecondaryContainer = palette.secondary,
            tertiary = palette.tertiary,
            onTertiary = palette.onPrimary,
            background = palette.bgBottom,
            onBackground = palette.textPrimary,
            surface = palette.dialogBg,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.panelBgElevated,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.borderLight,
            outlineVariant = palette.borderSubtle,
            error = palette.danger,
            onError = palette.onPrimary,
            errorContainer = palette.danger.copy(alpha = 0.2f),
            onErrorContainer = palette.danger
        )
    } else {
        lightColorScheme(
            primary = palette.primary,
            onPrimary = palette.onPrimary,
            primaryContainer = palette.primarySoft,
            onPrimaryContainer = palette.primary,
            secondary = palette.secondary,
            onSecondary = Color.White,
            secondaryContainer = palette.secondary.copy(alpha = 0.14f),
            onSecondaryContainer = palette.secondary,
            tertiary = palette.tertiary,
            onTertiary = Color.White,
            background = palette.bgBottom,
            onBackground = palette.textPrimary,
            surface = palette.dialogBg,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.panelBgElevated,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.borderSubtle,
            outlineVariant = palette.borderSubtle,
            error = palette.danger,
            onError = Color.White,
            errorContainer = palette.danger.copy(alpha = 0.14f),
            onErrorContainer = palette.danger
        )
    }

    CompositionLocalProvider(LocalSoloPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SoloTypography,
            shapes = GlassShapes,
            content = content
        )
    }
}
