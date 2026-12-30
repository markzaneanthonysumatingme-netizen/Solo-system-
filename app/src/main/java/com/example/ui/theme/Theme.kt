package com.example.ui.theme

import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlin.math.pow

enum class AppearanceMode(val displayName: String, val subtitle: String) {
    DARK("Dark Mode", "Minimal low-glare surfaces"),
    LIGHT("Light Mode", "Clean airy daylight surfaces"),
    CUSTOM("Custom Mode", "Full 12-token color control"),
    SYSTEM("System Default", "Follow device dark/light setting");

    companion object {
        fun fromName(name: String): AppearanceMode =
            entries.firstOrNull { it.name == name } ?: DARK
    }
}

enum class GlassSurfaceStyle(
    val displayName: String,
    val description: String
) {
    FROSTED("Frosted", "Balanced translucent frosted glass"),
    CLEAR("Clear", "Airy high-transparency glass"),
    SOLID("Solid", "Crisp opaque low-translucency surface");

    companion object {
        fun fromName(name: String): GlassSurfaceStyle =
            entries.firstOrNull { it.name == name } ?: FROSTED
    }
}

enum class CardBorderStyle(
    val displayName: String,
    val description: String
) {
    SPECULAR("Specular", "Directional top-left glass rim"),
    HAIRLINE("Hairline", "Uniform thin translucent border"),
    MINIMAL("Minimal", "Soft borderless glass depth");

    companion object {
        fun fromName(name: String): CardBorderStyle =
            entries.firstOrNull { it.name == name } ?: SPECULAR
    }
}

@Immutable
data class GlassAppearanceConfig(
    val glassOpacity: Float = 0.62f,
    val blurIntensity: Float = 0.56f,
    val ambientLightingEnabled: Boolean = true,
    val cardBorderStyle: CardBorderStyle = CardBorderStyle.SPECULAR
) {
    fun effectiveCardAlpha(style: GlassSurfaceStyle, isDark: Boolean): Float {
        val base = when (style) {
            GlassSurfaceStyle.SOLID -> if (isDark) 0.96f else 0.98f
            GlassSurfaceStyle.FROSTED -> glassOpacity.coerceIn(0.54f, 0.90f)
            GlassSurfaceStyle.CLEAR -> (glassOpacity * 0.72f).coerceIn(0.38f, 0.66f)
        }
        return if (isDark) base else (base + 0.16f).coerceAtMost(0.96f)
    }

    fun effectiveDockAlpha(style: GlassSurfaceStyle, isDark: Boolean): Float {
        return when (style) {
            GlassSurfaceStyle.SOLID -> if (isDark) 0.98f else 0.99f
            GlassSurfaceStyle.FROSTED -> (glassOpacity + 0.18f).coerceIn(0.72f, 0.92f)
            GlassSurfaceStyle.CLEAR -> (glassOpacity * 0.84f).coerceIn(0.52f, 0.78f)
        }
    }

    fun effectiveDialogAlpha(isDark: Boolean): Float = if (isDark) 0.92f else 0.96f
}

enum class AccentPreset(
    val displayName: String,
    val colorArgb: Long
) {
    ELECTRIC_BLUE("Electric Blue", 0xFF3B82F6L),
    PURPLE("Purple", 0xFF8B5CF6L),
    CRIMSON_RED("Crimson Red", 0xFFEF4444L),
    EMERALD_GREEN("Emerald Green", 0xFF10B981L),
    CYAN("Cyan", 0xFF2DD4BFL),
    ORANGE("Orange", 0xFFF97316L),
    GOLD("Gold", 0xFFEAB308L),
    PINK("Pink", 0xFFEC4899L),
    WHITE("White", 0xFFFFFFFFL),
    CUSTOM("Custom", 0xFF3B82F6L);

    fun resolveColor(customArgb: Long): Color {
        val raw = if (this == CUSTOM) customArgb else colorArgb
        return Color((raw or 0xFF000000L).toInt())
    }

    companion object {
        fun fromName(name: String): AccentPreset =
            entries.firstOrNull { it.name == name } ?: ELECTRIC_BLUE
    }
}

enum class BackgroundPreset(
    val displayName: String,
    val subtitle: String,
    val bgColor: Color,
    val secondaryBgColor: Color,
    val cardColor: Color,
    val elevatedColor: Color,
    val dockColor: Color,
    val borderColor: Color,
    val trackColor: Color
) {
    PURE_BLACK(
        displayName = "Pure Black",
        subtitle = "True AMOLED black",
        bgColor = Color(0xFF000000),
        secondaryBgColor = Color(0xFF0A0A0C),
        cardColor = Color(0xFF0D0E11),
        elevatedColor = Color(0xFF15171C),
        dockColor = Color(0xFF0B0C0F),
        borderColor = Color(0xFF202229),
        trackColor = Color(0xFF1C1E25)
    ),
    DEEP_CHARCOAL(
        displayName = "Deep Charcoal",
        subtitle = "Obsidian Liquid Glass default",
        bgColor = Color(0xFF06090F),
        secondaryBgColor = Color(0xFF0C121B),
        cardColor = Color(0xFF111824),
        elevatedColor = Color(0xFF182230),
        dockColor = Color(0xFF0E1520),
        borderColor = Color(0xFF233042),
        trackColor = Color(0xFF1C2634)
    ),
    MIDNIGHT_BLUE(
        displayName = "Midnight Blue",
        subtitle = "Cool deep slate",
        bgColor = Color(0xFF080E1A),
        secondaryBgColor = Color(0xFF0C1424),
        cardColor = Color(0xFF111B2E),
        elevatedColor = Color(0xFF17233B),
        dockColor = Color(0xFF0E1728),
        borderColor = Color(0xFF22304A),
        trackColor = Color(0xFF1B2740)
    ),
    DARK_GRAY(
        displayName = "Dark Gray",
        subtitle = "Soft matte graphite",
        bgColor = Color(0xFF141518),
        secondaryBgColor = Color(0xFF191B1F),
        cardColor = Color(0xFF1E2025),
        elevatedColor = Color(0xFF262930),
        dockColor = Color(0xFF1A1C21),
        borderColor = Color(0xFF2F333C),
        trackColor = Color(0xFF2A2E36)
    );

    companion object {
        fun fromName(name: String): BackgroundPreset =
            entries.firstOrNull { it.name == name } ?: DEEP_CHARCOAL
    }
}

enum class LightBackgroundPreset(
    val displayName: String,
    val subtitle: String,
    val bgColor: Color,
    val secondaryBgColor: Color,
    val cardColor: Color,
    val elevatedColor: Color,
    val dockColor: Color,
    val borderColor: Color,
    val trackColor: Color
) {
    PURE_WHITE(
        displayName = "Pure White",
        subtitle = "Crisp minimal canvas",
        bgColor = Color(0xFFFFFFFF),
        secondaryBgColor = Color(0xFFF8F9FB),
        cardColor = Color(0xFFFFFFFF),
        elevatedColor = Color(0xFFF3F4F6),
        dockColor = Color(0xFFFAFAFC),
        borderColor = Color(0xFFE5E7EB),
        trackColor = Color(0xFFEBECEF)
    ),
    SOFT_WHITE(
        displayName = "Soft White",
        subtitle = "Gentle low-glare white",
        bgColor = Color(0xFFF7F8FA),
        secondaryBgColor = Color(0xFFF0F2F5),
        cardColor = Color(0xFFFFFFFF),
        elevatedColor = Color(0xFFF2F3F6),
        dockColor = Color(0xFFFFFFFF),
        borderColor = Color(0xFFE2E5EB),
        trackColor = Color(0xFFE6E9EF)
    ),
    LIGHT_GRAY(
        displayName = "Light Gray",
        subtitle = "Structured neutral gray",
        bgColor = Color(0xFFECEEF2),
        secondaryBgColor = Color(0xFFE4E7EC),
        cardColor = Color(0xFFF7F8FA),
        elevatedColor = Color(0xFFFFFFFF),
        dockColor = Color(0xFFF5F6F8),
        borderColor = Color(0xFFD5DAE2),
        trackColor = Color(0xFFDDE1E8)
    ),
    WARM_WHITE(
        displayName = "Warm White",
        subtitle = "Soft paper tone",
        bgColor = Color(0xFFF9F7F3),
        secondaryBgColor = Color(0xFFF2EFE9),
        cardColor = Color(0xFFFFFEFC),
        elevatedColor = Color(0xFFF5F2EC),
        dockColor = Color(0xFFFFFEFC),
        borderColor = Color(0xFFE6E0D6),
        trackColor = Color(0xFFEAE4DA)
    ),
    LAVENDER_MIST(
        displayName = "Lavender Mist",
        subtitle = "Dreamy pastel glass canvas",
        bgColor = Color(0xFFF1EDFC),
        secondaryBgColor = Color(0xFFE9E2FB),
        cardColor = Color(0xFFFFFFFF),
        elevatedColor = Color(0xFFFAF8FF),
        dockColor = Color(0xFFFCFBFF),
        borderColor = Color(0xFFE2D9F7),
        trackColor = Color(0xFFEAE4F8)
    );

    companion object {
        fun fromName(name: String): LightBackgroundPreset =
            entries.firstOrNull { it.name == name } ?: SOFT_WHITE
    }
}

/**
 * 12 editable tokens for Custom Mode and saved Custom Themes.
 */
@Immutable
data class CustomThemeTokens(
    val mainBackground: Long = 0xFF0C0D10L,
    val secondaryBackground: Long = 0xFF111317L,
    val surface: Long = 0xFF15171CL,
    val primaryText: Long = 0xFFF4F5F7L,
    val secondaryText: Long = 0xFF9AA3B2L,
    val accent: Long = 0xFF3B82F6L,
    val buttonColor: Long = 0xFF3B82F6L,
    val navBackground: Long = 0xFF121419L,
    val navActiveIndicator: Long = 0xFF1E2B44L,
    val borderDivider: Long = 0xFF252932L,
    val progressIndicator: Long = 0xFF3B82F6L,
    val interactiveControl: Long = 0xFF3B82F6L
) {
    fun isDark(): Boolean = Color((mainBackground or 0xFF000000L).toInt()).luminance() < 0.45f
}

/**
 * 9 curated built-in theme presets required by Part 2.
 */
enum class BuiltInThemePreset(
    val displayName: String,
    val subtitle: String,
    val isDark: Boolean,
    val mode: AppearanceMode,
    val darkBg: BackgroundPreset,
    val lightBg: LightBackgroundPreset,
    val accentPreset: AccentPreset,
    val customAccentArgb: Long,
    val tokens: CustomThemeTokens
) {
    MIDNIGHT(
        displayName = "Midnight",
        subtitle = "Deep navy & electric blue",
        isDark = true,
        mode = AppearanceMode.DARK,
        darkBg = BackgroundPreset.MIDNIGHT_BLUE,
        lightBg = LightBackgroundPreset.SOFT_WHITE,
        accentPreset = AccentPreset.ELECTRIC_BLUE,
        customAccentArgb = 0xFF3B82F6L,
        tokens = CustomThemeTokens(
            mainBackground = 0xFF080E1AL, secondaryBackground = 0xFF0C1424L, surface = 0xFF111B2EL,
            primaryText = 0xFFF1F5F9L, secondaryText = 0xFF94A3B8L, accent = 0xFF3B82F6L,
            buttonColor = 0xFF3B82F6L, navBackground = 0xFF0E1728L, navActiveIndicator = 0xFF1A2D4EL,
            borderDivider = 0xFF22304AL, progressIndicator = 0xFF3B82F6L, interactiveControl = 0xFF3B82F6L
        )
    ),
    OBSIDIAN(
        displayName = "Obsidian",
        subtitle = "Pure black & crisp white",
        isDark = true,
        mode = AppearanceMode.DARK,
        darkBg = BackgroundPreset.PURE_BLACK,
        lightBg = LightBackgroundPreset.PURE_WHITE,
        accentPreset = AccentPreset.WHITE,
        customAccentArgb = 0xFFFFFFFFL,
        tokens = CustomThemeTokens(
            mainBackground = 0xFF000000L, secondaryBackground = 0xFF0A0A0CL, surface = 0xFF0D0E11L,
            primaryText = 0xFFFFFFFFL, secondaryText = 0xFFA1A1AAL, accent = 0xFFFFFFFFL,
            buttonColor = 0xFFFFFFFFL, navBackground = 0xFF0B0C0FL, navActiveIndicator = 0xFF23252CL,
            borderDivider = 0xFF202229L, progressIndicator = 0xFFFFFFFFL, interactiveControl = 0xFFFFFFFFL
        )
    ),
    GRAPHITE(
        displayName = "Graphite",
        subtitle = "Matte charcoal & steel blue",
        isDark = true,
        mode = AppearanceMode.DARK,
        darkBg = BackgroundPreset.DARK_GRAY,
        lightBg = LightBackgroundPreset.LIGHT_GRAY,
        accentPreset = AccentPreset.CYAN,
        customAccentArgb = 0xFF38BDF8L,
        tokens = CustomThemeTokens(
            mainBackground = 0xFF141518L, secondaryBackground = 0xFF191B1FL, surface = 0xFF1E2025L,
            primaryText = 0xFFF3F4F6L, secondaryText = 0xFF9CA3AFL, accent = 0xFF38BDF8L,
            buttonColor = 0xFF38BDF8L, navBackground = 0xFF1A1C21L, navActiveIndicator = 0xFF233240L,
            borderDivider = 0xFF2F333CL, progressIndicator = 0xFF38BDF8L, interactiveControl = 0xFF38BDF8L
        )
    ),
    OCEAN(
        displayName = "Ocean",
        subtitle = "Dark teal slate & cyan",
        isDark = true,
        mode = AppearanceMode.CUSTOM,
        darkBg = BackgroundPreset.MIDNIGHT_BLUE,
        lightBg = LightBackgroundPreset.SOFT_WHITE,
        accentPreset = AccentPreset.CYAN,
        customAccentArgb = 0xFF06B6D4L,
        tokens = CustomThemeTokens(
            mainBackground = 0xFF071318L, secondaryBackground = 0xFF0C1C23L, surface = 0xFF10242DL,
            primaryText = 0xFFECFEFFL, secondaryText = 0xFF8FB0BBL, accent = 0xFF06B6D4L,
            buttonColor = 0xFF06B6D4L, navBackground = 0xFF0B1A21L, navActiveIndicator = 0xFF123743L,
            borderDivider = 0xFF1D3944L, progressIndicator = 0xFF06B6D4L, interactiveControl = 0xFF22D3EEL
        )
    ),
    LAVENDER(
        displayName = "Lavender",
        subtitle = "Smoked plum & soft violet",
        isDark = true,
        mode = AppearanceMode.CUSTOM,
        darkBg = BackgroundPreset.DEEP_CHARCOAL,
        lightBg = LightBackgroundPreset.SOFT_WHITE,
        accentPreset = AccentPreset.PURPLE,
        customAccentArgb = 0xFF8B5CF6L,
        tokens = CustomThemeTokens(
            mainBackground = 0xFF0F0D15L, secondaryBackground = 0xFF15121EL, surface = 0xFF1A1625L,
            primaryText = 0xFFF5F3FFL, secondaryText = 0xFFA49DB8L, accent = 0xFF9F7AFAL,
            buttonColor = 0xFF8B5CF6L, navBackground = 0xFF14111CL, navActiveIndicator = 0xFF2A2242L,
            borderDivider = 0xFF2D273FL, progressIndicator = 0xFF9F7AFAL, interactiveControl = 0xFFA78BFAL
        )
    ),
    EMERALD(
        displayName = "Emerald",
        subtitle = "Deep pine & emerald green",
        isDark = true,
        mode = AppearanceMode.CUSTOM,
        darkBg = BackgroundPreset.DEEP_CHARCOAL,
        lightBg = LightBackgroundPreset.SOFT_WHITE,
        accentPreset = AccentPreset.EMERALD_GREEN,
        customAccentArgb = 0xFF10B981L,
        tokens = CustomThemeTokens(
            mainBackground = 0xFF09120FL, secondaryBackground = 0xFF0E1A16L, surface = 0xFF12211CL,
            primaryText = 0xFFECFDF5L, secondaryText = 0xFF8FAEA3L, accent = 0xFF10B981L,
            buttonColor = 0xFF10B981L, navBackground = 0xFF0C1814L, navActiveIndicator = 0xFF14352AL,
            borderDivider = 0xFF1E372EL, progressIndicator = 0xFF10B981L, interactiveControl = 0xFF34D399L
        )
    ),
    CRIMSON(
        displayName = "Crimson",
        subtitle = "Obsidian charcoal & crimson",
        isDark = true,
        mode = AppearanceMode.CUSTOM,
        darkBg = BackgroundPreset.DEEP_CHARCOAL,
        lightBg = LightBackgroundPreset.SOFT_WHITE,
        accentPreset = AccentPreset.CRIMSON_RED,
        customAccentArgb = 0xFFEF4444L,
        tokens = CustomThemeTokens(
            mainBackground = 0xFF120B0CL, secondaryBackground = 0xFF191012L, surface = 0xFF201417L,
            primaryText = 0xFFFEF2F2L, secondaryText = 0xFFB59A9EL, accent = 0xFFEF4444L,
            buttonColor = 0xFFEF4444L, navBackground = 0xFF170F11L, navActiveIndicator = 0xFF3A1A1FL,
            borderDivider = 0xFF362226L, progressIndicator = 0xFFEF4444L, interactiveControl = 0xFFF87171L
        )
    ),
    MINIMAL_WHITE(
        displayName = "Minimal White",
        subtitle = "Clean daylight & ink black",
        isDark = false,
        mode = AppearanceMode.LIGHT,
        darkBg = BackgroundPreset.PURE_BLACK,
        lightBg = LightBackgroundPreset.PURE_WHITE,
        accentPreset = AccentPreset.CUSTOM,
        customAccentArgb = 0xFF111827L,
        tokens = CustomThemeTokens(
            mainBackground = 0xFFFFFFFFL, secondaryBackground = 0xFFF8F9FBL, surface = 0xFFFFFFFFL,
            primaryText = 0xFF111827L, secondaryText = 0xFF6B7280L, accent = 0xFF111827L,
            buttonColor = 0xFF111827L, navBackground = 0xFFFAFAFCFL, navActiveIndicator = 0xFFECEEF2L,
            borderDivider = 0xFFE5E7EBL, progressIndicator = 0xFF111827L, interactiveControl = 0xFF111827L
        )
    ),
    SOFT_GRAY(
        displayName = "Soft Gray",
        subtitle = "Airy stone & slate blue",
        isDark = false,
        mode = AppearanceMode.LIGHT,
        darkBg = BackgroundPreset.DARK_GRAY,
        lightBg = LightBackgroundPreset.LIGHT_GRAY,
        accentPreset = AccentPreset.ELECTRIC_BLUE,
        customAccentArgb = 0xFF2563EBL,
        tokens = CustomThemeTokens(
            mainBackground = 0xFFECEEF2L, secondaryBackground = 0xFFE4E7ECL, surface = 0xFFF7F8FAL,
            primaryText = 0xFF111827L, secondaryText = 0xFF525A67L, accent = 0xFF2563EBL,
            buttonColor = 0xFF2563EBL, navBackground = 0xFFF5F6F8L, navActiveIndicator = 0xFFDBEAFEFL,
            borderDivider = 0xFFD5DAE2L, progressIndicator = 0xFF2563EBL, interactiveControl = 0xFF2563EBL
        )
    ),
    PASTEL_LAVENDER(
        displayName = "Pastel Lavender",
        subtitle = "Soft lilac bento & periwinkle",
        isDark = false,
        mode = AppearanceMode.CUSTOM,
        darkBg = BackgroundPreset.DEEP_CHARCOAL,
        lightBg = LightBackgroundPreset.LAVENDER_MIST,
        accentPreset = AccentPreset.CUSTOM,
        customAccentArgb = 0xFF8A74F4L,
        tokens = CustomThemeTokens(
            mainBackground = 0xFFF1EDFCL, secondaryBackground = 0xFFE9E2FBL, surface = 0xFFFFFFFFL,
            primaryText = 0xFF1E1A3AL, secondaryText = 0xFF6B658FL, accent = 0xFF8A74F4L,
            buttonColor = 0xFF8A74F4L, navBackground = 0xFFFCFBFFL, navActiveIndicator = 0xFFEDE7FDL,
            borderDivider = 0xFFE3DBF8L, progressIndicator = 0xFF8A74F4L, interactiveControl = 0xFF8A74F4L
        )
    );

    companion object {
        fun fromName(name: String): BuiltInThemePreset? =
            entries.firstOrNull { it.name == name }
    }
}

fun contrastingContentColor(background: Color): Color {
    fun channel(c: Float): Float =
        if (c <= 0.03928f) c / 12.92f else ((c + 0.055f) / 1.055f).pow(2.4f)
    val luminance = 0.2126f * channel(background.red) +
        0.7152f * channel(background.green) +
        0.0722f * channel(background.blue)
    val darkText = Color(0xFF0B0C0F)
    val darkLum = 0.0036f
    val contrastWithWhite = (1.0f + 0.05f) / (luminance + 0.05f)
    val contrastWithDark = (luminance + 0.05f) / (darkLum + 0.05f)
    return if (contrastWithDark >= contrastWithWhite) darkText else Color.White
}

@Immutable
data class SystemPalette(
    val mode: AppearanceMode,
    val glassStyle: GlassSurfaceStyle,
    val accentPreset: AccentPreset,
    val backgroundPreset: BackgroundPreset,
    val lightBackgroundPreset: LightBackgroundPreset,
    val customAccentArgb: Long,
    val isDark: Boolean,
    val bgTop: Color,
    val bgBottom: Color,
    val secondaryBg: Color,
    val primary: Color,
    val onPrimary: Color,
    val primarySoft: Color,
    val buttonColor: Color,
    val onButton: Color,
    val progressColor: Color,
    val controlColor: Color,
    val secondary: Color,
    val success: Color,
    val danger: Color,
    val warning: Color,
    val panelBg: Color,
    val panelBgElevated: Color,
    val dialogBg: Color,
    val dockBg: Color,
    val navActiveIndicator: Color,
    val borderLight: Color,
    val borderSubtle: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val chipUnselectedBg: Color,
    val trackBg: Color,
    val overlayScrim: Color,
    val chartGrid: Color,
    val innerTileBg: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val sidebarStart: Color,
    val sidebarEnd: Color,
    val pastelLavender: Color,
    val pastelPink: Color,
    val pastelMint: Color,
    val pastelAmber: Color,
    val pastelSky: Color,
    val inkLavender: Color,
    val inkPink: Color,
    val inkMint: Color,
    val inkAmber: Color,
    val inkSky: Color
) {
    val surface: Color get() = panelBg
    val surfaceAlt: Color get() = innerTileBg
}

private fun longToColor(argb: Long): Color = Color((argb or 0xFF000000L).toInt())

fun buildSystemPalette(
    mode: AppearanceMode = AppearanceMode.DARK,
    accentPreset: AccentPreset = AccentPreset.ELECTRIC_BLUE,
    customAccentArgb: Long = 0xFF3B82F6L,
    backgroundPreset: BackgroundPreset = BackgroundPreset.DEEP_CHARCOAL,
    lightBackgroundPreset: LightBackgroundPreset = LightBackgroundPreset.SOFT_WHITE,
    glassStyle: GlassSurfaceStyle = GlassSurfaceStyle.FROSTED,
    systemIsDark: Boolean = true,
    scheduledLightActive: Boolean = false,
    customTokens: CustomThemeTokens? = null
): SystemPalette {
    val effectiveMode = when {
        mode == AppearanceMode.CUSTOM && customTokens != null -> AppearanceMode.CUSTOM
        mode == AppearanceMode.SYSTEM -> if (systemIsDark) AppearanceMode.DARK else AppearanceMode.LIGHT
        scheduledLightActive -> AppearanceMode.LIGHT
        else -> mode
    }

    if (effectiveMode == AppearanceMode.CUSTOM && customTokens != null) {
        val bg = longToColor(customTokens.mainBackground)
        val secBg = longToColor(customTokens.secondaryBackground)
        val surface = longToColor(customTokens.surface)
        val text1 = longToColor(customTokens.primaryText)
        val text2 = longToColor(customTokens.secondaryText)
        val accent = longToColor(customTokens.accent)
        val btn = longToColor(customTokens.buttonColor)
        val navBg = longToColor(customTokens.navBackground)
        val navPill = longToColor(customTokens.navActiveIndicator)
        val border = longToColor(customTokens.borderDivider)
        val progress = longToColor(customTokens.progressIndicator)
        val control = longToColor(customTokens.interactiveControl)
        val dark = customTokens.isDark()
        val elevated = if (dark) lerp(surface, Color.White, 0.05f) else lerp(surface, Color.Black, 0.03f)
        val muted = lerp(text2, bg, 0.24f)
        val track = if (dark) lerp(surface, Color.White, 0.09f) else lerp(surface, Color.Black, 0.08f)

        return SystemPalette(
            mode = AppearanceMode.CUSTOM,
            glassStyle = glassStyle,
            accentPreset = accentPreset,
            backgroundPreset = backgroundPreset,
            lightBackgroundPreset = lightBackgroundPreset,
            customAccentArgb = customTokens.accent or 0xFF000000L,
            isDark = dark,
            bgTop = bg,
            bgBottom = bg,
            secondaryBg = secBg,
            primary = accent,
            onPrimary = contrastingContentColor(accent),
            primarySoft = navPill,
            buttonColor = btn,
            onButton = contrastingContentColor(btn),
            progressColor = progress,
            controlColor = control,
            secondary = lerp(accent, text1, 0.25f),
            success = if (dark) Color(0xFF22C55E) else Color(0xFF16A34A),
            danger = if (dark) Color(0xFFEF4444) else Color(0xFFDC2626),
            warning = if (dark) Color(0xFFF59E0B) else Color(0xFFD97706),
            panelBg = surface,
            panelBgElevated = elevated,
            dialogBg = elevated,
            dockBg = navBg,
            navActiveIndicator = navPill,
            borderLight = border,
            borderSubtle = border,
            textPrimary = text1,
            textSecondary = text2,
            textMuted = muted,
            chipUnselectedBg = secBg,
            trackBg = track,
            overlayScrim = Color.Black.copy(alpha = if (dark) 0.7f else 0.42f),
            chartGrid = border,
            innerTileBg = secBg,
            heroStart = if (dark) lerp(accent, bg, 0.58f) else lerp(accent, Color.White, 0.42f),
            heroEnd = if (dark) lerp(surface, accent, 0.24f) else lerp(accent, Color(0xFFD8D0FC), 0.55f),
            sidebarStart = if (dark) lerp(bg, accent, 0.14f) else lerp(accent, Color(0xFF7B6DF0), 0.35f),
            sidebarEnd = if (dark) lerp(navBg, accent, 0.08f) else lerp(accent, Color(0xFFA997F8), 0.55f),
            pastelLavender = if (dark) Color(0xFF141D28) else Color(0xFFEEE9FD),
            pastelPink = if (dark) Color(0xFF221A22) else Color(0xFFFDEBF4),
            pastelMint = if (dark) Color(0xFF102422) else Color(0xFFE6F8F0),
            pastelAmber = if (dark) Color(0xFF231E14) else Color(0xFFFEF3E1),
            pastelSky = if (dark) Color(0xFF102029) else Color(0xFFE8F3FF),
            inkLavender = if (dark) Color(0xFFB4C5D6) else Color(0xFF735CE6),
            inkPink = if (dark) Color(0xFFD6A4B8) else Color(0xFFDC4D8F),
            inkMint = if (dark) Color(0xFF5EEAD4) else Color(0xFF119E6F),
            inkAmber = if (dark) Color(0xFFF2C97D) else Color(0xFFD9820B),
            inkSky = if (dark) Color(0xFF67E8F9) else Color(0xFF2B7CE9)
        )
    }

    val isDark = effectiveMode != AppearanceMode.LIGHT
    val rawAccent = accentPreset.resolveColor(customAccentArgb)
    // Ensure White accent remains clearly visible on Light Mode surfaces
    val primary = if (!isDark && rawAccent.luminance() > 0.85f) Color(0xFF111827) else rawAccent
    val onPrimary = contrastingContentColor(primary)
    val secondary = if (isDark) {
        if (accentPreset == AccentPreset.WHITE) Color(0xFFA1A1AA) else lerp(primary, Color.White, 0.22f)
    } else {
        lerp(primary, Color.Black, 0.18f)
    }

    val bg = if (isDark) backgroundPreset.bgColor else lightBackgroundPreset.bgColor
    val secBg = if (isDark) backgroundPreset.secondaryBgColor else lightBackgroundPreset.secondaryBgColor
    val cardBase = if (isDark) backgroundPreset.cardColor else lightBackgroundPreset.cardColor
    val elevBase = if (isDark) backgroundPreset.elevatedColor else lightBackgroundPreset.elevatedColor
    val dockBase = if (isDark) backgroundPreset.dockColor else lightBackgroundPreset.dockColor
    val border = if (isDark) backgroundPreset.borderColor else lightBackgroundPreset.borderColor
    val track = if (isDark) backgroundPreset.trackColor else lightBackgroundPreset.trackColor

    val panelAlpha = when (glassStyle) {
        GlassSurfaceStyle.SOLID -> 1.0f
        GlassSurfaceStyle.FROSTED -> if (isDark) 0.94f else 0.97f
        GlassSurfaceStyle.CLEAR -> if (isDark) 0.82f else 0.88f
    }
    val softAlpha = if (isDark) 0.16f else 0.12f

    return SystemPalette(
        mode = effectiveMode,
        glassStyle = glassStyle,
        accentPreset = accentPreset,
        backgroundPreset = backgroundPreset,
        lightBackgroundPreset = lightBackgroundPreset,
        customAccentArgb = customAccentArgb or 0xFF000000L,
        isDark = isDark,
        bgTop = bg,
        bgBottom = bg,
        secondaryBg = secBg,
        primary = primary,
        onPrimary = onPrimary,
        primarySoft = primary.copy(alpha = softAlpha),
        buttonColor = primary,
        onButton = onPrimary,
        progressColor = primary,
        controlColor = primary,
        secondary = secondary,
        success = if (isDark) Color(0xFF22C55E) else Color(0xFF16A34A),
        danger = if (isDark) Color(0xFFEF4444) else Color(0xFFDC2626),
        warning = if (isDark) Color(0xFFF59E0B) else Color(0xFFD97706),
        panelBg = cardBase.copy(alpha = panelAlpha),
        panelBgElevated = elevBase,
        dialogBg = elevBase,
        dockBg = dockBase,
        navActiveIndicator = primary.copy(alpha = softAlpha),
        borderLight = if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.10f),
        borderSubtle = border,
        textPrimary = if (isDark) Color(0xFFF4F7FA) else Color(0xFF101828),
        textSecondary = if (isDark) Color(0xFFA6B0BD) else Color(0xFF475467),
        textMuted = if (isDark) Color(0xFF7D8896) else Color(0xFF5D6574),
        chipUnselectedBg = secBg,
        trackBg = track,
        overlayScrim = Color.Black.copy(alpha = if (isDark) 0.7f else 0.40f),
        chartGrid = border,
        innerTileBg = secBg,
        heroStart = if (isDark) lerp(primary, bg, 0.60f) else lerp(primary, Color.White, 0.42f),
        heroEnd = if (isDark) lerp(cardBase, primary, 0.25f) else lerp(primary, Color(0xFFD8D0FC), 0.55f),
        sidebarStart = if (isDark) lerp(bg, primary, 0.14f) else lerp(primary, Color(0xFF7B6DF0), 0.35f),
        sidebarEnd = if (isDark) lerp(dockBase, primary, 0.08f) else lerp(primary, Color(0xFFA997F8), 0.55f),
        pastelLavender = if (isDark) Color(0xFF141D28) else Color(0xFFEEE9FD),
        pastelPink = if (isDark) Color(0xFF221A22) else Color(0xFFFDEBF4),
        pastelMint = if (isDark) Color(0xFF102422) else Color(0xFFE6F8F0),
        pastelAmber = if (isDark) Color(0xFF231E14) else Color(0xFFFEF3E1),
        pastelSky = if (isDark) Color(0xFF102029) else Color(0xFFE8F3FF),
        inkLavender = if (isDark) Color(0xFFB4C5D6) else Color(0xFF735CE6),
        inkPink = if (isDark) Color(0xFFD6A4B8) else Color(0xFFDC4D8F),
        inkMint = if (isDark) Color(0xFF5EEAD4) else Color(0xFF119E6F),
        inkAmber = if (isDark) Color(0xFFF2C97D) else Color(0xFFD9820B),
        inkSky = if (isDark) Color(0xFF67E8F9) else Color(0xFF2B7CE9)
    )
}

val LocalSystemPalette = staticCompositionLocalOf { buildSystemPalette() }
val LocalReducedMotion = staticCompositionLocalOf { false }
val LocalGlassConfig = staticCompositionLocalOf { GlassAppearanceConfig() }

val AppColors: SystemPalette
    @Composable
    @ReadOnlyComposable
    get() = LocalSystemPalette.current

val AppGlass: GlassAppearanceConfig
    @Composable
    @ReadOnlyComposable
    get() = LocalGlassConfig.current

private val UltraMinimalShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
private fun animateToken(target: Color, durationMs: Int, label: String): Color {
    val c by animateColorAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = durationMs, easing = FastOutSlowInEasing),
        label = label
    )
    return c
}

@Composable
fun SystemTheme(
    mode: AppearanceMode = AppearanceMode.DARK,
    accentPreset: AccentPreset = AccentPreset.ELECTRIC_BLUE,
    customAccentArgb: Long = 0xFF3B82F6L,
    backgroundPreset: BackgroundPreset = BackgroundPreset.DEEP_CHARCOAL,
    lightBackgroundPreset: LightBackgroundPreset = LightBackgroundPreset.SOFT_WHITE,
    glassStyle: GlassSurfaceStyle = GlassSurfaceStyle.FROSTED,
    glassConfig: GlassAppearanceConfig = GlassAppearanceConfig(),
    scheduledLightActive: Boolean = false,
    customTokens: CustomThemeTokens? = null,
    onEffectiveDarkModeChange: ((Boolean) -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemIsDark = isSystemInDarkTheme()
    val reducedMotion = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }

    val raw = remember(
        mode, accentPreset, customAccentArgb, backgroundPreset,
        lightBackgroundPreset, glassStyle, systemIsDark, scheduledLightActive, customTokens
    ) {
        buildSystemPalette(
            mode = mode,
            accentPreset = accentPreset,
            customAccentArgb = customAccentArgb,
            backgroundPreset = backgroundPreset,
            lightBackgroundPreset = lightBackgroundPreset,
            glassStyle = glassStyle,
            systemIsDark = systemIsDark,
            scheduledLightActive = scheduledLightActive,
            customTokens = customTokens
        )
    }

    androidx.compose.runtime.LaunchedEffect(raw.isDark) {
        onEffectiveDarkModeChange?.invoke(raw.isDark)
    }

    val animMs = if (reducedMotion) 0 else 220
    val animated = raw.copy(
        bgTop = animateToken(raw.bgTop, animMs, "bgTop"),
        bgBottom = animateToken(raw.bgBottom, animMs, "bgBottom"),
        secondaryBg = animateToken(raw.secondaryBg, animMs, "secondaryBg"),
        primary = animateToken(raw.primary, animMs, "primary"),
        onPrimary = animateToken(raw.onPrimary, animMs, "onPrimary"),
        primarySoft = animateToken(raw.primarySoft, animMs, "primarySoft"),
        buttonColor = animateToken(raw.buttonColor, animMs, "buttonColor"),
        onButton = animateToken(raw.onButton, animMs, "onButton"),
        progressColor = animateToken(raw.progressColor, animMs, "progressColor"),
        controlColor = animateToken(raw.controlColor, animMs, "controlColor"),
        panelBg = animateToken(raw.panelBg, animMs, "panelBg"),
        panelBgElevated = animateToken(raw.panelBgElevated, animMs, "panelBgElevated"),
        dialogBg = animateToken(raw.dialogBg, animMs, "dialogBg"),
        dockBg = animateToken(raw.dockBg, animMs, "dockBg"),
        navActiveIndicator = animateToken(raw.navActiveIndicator, animMs, "navActiveIndicator"),
        borderSubtle = animateToken(raw.borderSubtle, animMs, "borderSubtle"),
        textPrimary = animateToken(raw.textPrimary, animMs, "textPrimary"),
        textSecondary = animateToken(raw.textSecondary, animMs, "textSecondary"),
        textMuted = animateToken(raw.textMuted, animMs, "textMuted"),
        innerTileBg = animateToken(raw.innerTileBg, animMs, "innerTileBg"),
        trackBg = animateToken(raw.trackBg, animMs, "trackBg")
    )

    val colorScheme = if (raw.isDark) {
        darkColorScheme(
            primary = animated.primary,
            onPrimary = animated.onPrimary,
            primaryContainer = animated.primarySoft,
            onPrimaryContainer = animated.primary,
            secondary = animated.secondary,
            onSecondary = contrastingContentColor(animated.secondary),
            background = animated.bgBottom,
            onBackground = animated.textPrimary,
            surface = animated.dialogBg,
            onSurface = animated.textPrimary,
            surfaceVariant = animated.panelBgElevated,
            onSurfaceVariant = animated.textSecondary,
            outline = animated.borderLight,
            outlineVariant = animated.borderSubtle,
            error = animated.danger,
            onError = Color.White
        )
    } else {
        lightColorScheme(
            primary = animated.primary,
            onPrimary = animated.onPrimary,
            primaryContainer = animated.primarySoft,
            onPrimaryContainer = animated.primary,
            secondary = animated.secondary,
            onSecondary = contrastingContentColor(animated.secondary),
            background = animated.bgBottom,
            onBackground = animated.textPrimary,
            surface = animated.dialogBg,
            onSurface = animated.textPrimary,
            surfaceVariant = animated.panelBgElevated,
            onSurfaceVariant = animated.textSecondary,
            outline = animated.borderLight,
            outlineVariant = animated.borderSubtle,
            error = animated.danger,
            onError = Color.White
        )
    }

    CompositionLocalProvider(
        LocalSystemPalette provides animated,
        LocalReducedMotion provides reducedMotion,
        LocalGlassConfig provides glassConfig
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SystemTypography,
            shapes = UltraMinimalShapes,
            content = content
        )
    }
}
