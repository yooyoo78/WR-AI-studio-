package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import com.example.data.model.AppDarkThemePreset

// Modern Minimal Dark Default Tokens (Obsidian Graphite & Muted Champagne Gold / Slate Cyan)
val HextechObsidian = Color(0xFF08090C)
val HextechNavy = Color(0xFF0E1015)
val HextechSurface = Color(0xFF151820)
val HextechSurfaceHigh = Color(0xFF1D212C)
val HextechSurfaceHighest = Color(0xFF262B38)

// Refined Muted Gold & Slate Cyan Accents (Calm, Non-Glaring Minimalist Accents)
val HextechGold = Color(0xFFD8B979)
val HextechGoldBright = Color(0xFFEFE0BA)
val HextechGoldMuted = Color(0xFF9B8352)
val ArcaneCyan = Color(0xFF6BB6D6)
val ArcaneCyanSoft = Color(0xFF4E99BA)

// Clean High-Readability Text Tokens
val TextPrimaryLight = Color(0xFFF3F4F6)
val TextSecondaryLight = Color(0xFFCBD2DF)
val TextMutedLight = Color(0xFF8E97A8)

// Calm Desaturated Tactical Semantic Colors
val AdvantageEmerald = Color(0xFF52C79A)
val ThreatCrimson = Color(0xFFE07A7A)
val WarningAmber = Color(0xFFE0B468)
val SkillViolet = Color(0xFFA8A4CE)

// Hairline Neutral Outline Tokens (used sparingly or in High Contrast mode)
val HextechOutline = Color(0xFF2A2F3D)
val HextechOutlineHighContrast = Color(0xFF6B7A99)

data class RiftThemePalette(
  val preset: AppDarkThemePreset,
  val background: Color,
  val surfaceNavy: Color,
  val surface: Color,
  val surfaceHigh: Color,
  val surfaceHighest: Color,
  val heroTopTint: Color,
  val primary: Color,
  val primaryBright: Color,
  val primaryMuted: Color,
  val onPrimary: Color,
  val primaryContainer: Color,
  val secondary: Color,
  val secondarySoft: Color,
  val onSecondary: Color,
  val secondaryContainer: Color,
  val onSecondaryContainer: Color,
  val tertiary: Color,
  val onTertiary: Color,
  val outline: Color,
  val outlineVariant: Color,
  val outlineHighContrast: Color,
  val textPrimary: Color = TextPrimaryLight,
  val textSecondary: Color = TextSecondaryLight,
  val textMuted: Color = TextMutedLight,
)

fun riftPaletteFor(preset: AppDarkThemePreset): RiftThemePalette =
  when (preset) {
    // 1. Obsidian Graphite + Soft Slate Cyan & Refined Gold (Default Minimal Dark)
    AppDarkThemePreset.HEXTECH_OBSIDIAN ->
      RiftThemePalette(
        preset = preset,
        background = HextechObsidian,
        surfaceNavy = HextechNavy,
        surface = HextechSurface,
        surfaceHigh = HextechSurfaceHigh,
        surfaceHighest = HextechSurfaceHighest,
        heroTopTint = Color(0xFF181C25),
        primary = HextechGold,
        primaryBright = HextechGoldBright,
        primaryMuted = HextechGoldMuted,
        onPrimary = Color(0xFF141008),
        primaryContainer = Color(0xFF2A251B),
        secondary = ArcaneCyan,
        secondarySoft = ArcaneCyanSoft,
        onSecondary = Color(0xFF07161E),
        secondaryContainer = Color(0xFF172731),
        onSecondaryContainer = Color(0xFFD6EEF7),
        tertiary = SkillViolet,
        onTertiary = Color(0xFF121122),
        outline = HextechOutline,
        outlineVariant = Color(0xFF1E222D),
        outlineHighContrast = HextechOutlineHighContrast,
      )

    // 2. Matte Dusk Slate + Muted Lavender
    AppDarkThemePreset.VOID_ABYSS ->
      RiftThemePalette(
        preset = preset,
        background = Color(0xFF09090D),
        surfaceNavy = Color(0xFF101017),
        surface = Color(0xFF171721),
        surfaceHigh = Color(0xFF20202E),
        surfaceHighest = Color(0xFF2A2A3B),
        heroTopTint = Color(0xFF1A1926),
        primary = Color(0xFFBFAEE3),
        primaryBright = Color(0xFFE4DCF7),
        primaryMuted = Color(0xFF8E7CB8),
        onPrimary = Color(0xFF140F22),
        primaryContainer = Color(0xFF272238),
        secondary = Color(0xFF82B6D9),
        secondarySoft = Color(0xFF6397BA),
        onSecondary = Color(0xFF081722),
        secondaryContainer = Color(0xFF1B2733),
        onSecondaryContainer = Color(0xFFDCEEFB),
        tertiary = Color(0xFFD6A8C4),
        onTertiary = Color(0xFF210E19),
        outline = Color(0xFF2F2D40),
        outlineVariant = Color(0xFF201F2E),
        outlineHighContrast = Color(0xFF7B72A3),
      )

    // 3. Matte Forest Charcoal + Soft Sage Emerald
    AppDarkThemePreset.SHADOW_EMERALD ->
      RiftThemePalette(
        preset = preset,
        background = Color(0xFF070A09),
        surfaceNavy = Color(0xFF0D1210),
        surface = Color(0xFF141B18),
        surfaceHigh = Color(0xFF1C2521),
        surfaceHighest = Color(0xFF25302B),
        heroTopTint = Color(0xFF16201C),
        primary = Color(0xFF6BC497),
        primaryBright = Color(0xFFB4E8CD),
        primaryMuted = Color(0xFF4B9670),
        onPrimary = Color(0xFF061C11),
        primaryContainer = Color(0xFF172B22),
        secondary = Color(0xFFD6BA7A),
        secondarySoft = Color(0xFFAE9359),
        onSecondary = Color(0xFF1A1406),
        secondaryContainer = Color(0xFF292417),
        onSecondaryContainer = Color(0xFFF2E6C9),
        tertiary = Color(0xFF73BFC2),
        onTertiary = Color(0xFF061A1B),
        outline = Color(0xFF2A3832),
        outlineVariant = Color(0xFF1C2722),
        outlineHighContrast = Color(0xFF69A389),
      )

    // 4. Pure OLED Black + Refined Brushed Gold
    AppDarkThemePreset.TACTICAL_CARBON ->
      RiftThemePalette(
        preset = preset,
        background = Color(0xFF000000),
        surfaceNavy = Color(0xFF090A0D),
        surface = Color(0xFF111318),
        surfaceHigh = Color(0xFF1A1D24),
        surfaceHighest = Color(0xFF232730),
        heroTopTint = Color(0xFF14161D),
        primary = Color(0xFFE2C27D),
        primaryBright = Color(0xFFF5E5B8),
        primaryMuted = Color(0xFFA38A53),
        onPrimary = Color(0xFF140F05),
        primaryContainer = Color(0xFF292317),
        secondary = Color(0xFFD1D5DB),
        secondarySoft = Color(0xFF9CA3AF),
        onSecondary = Color(0xFF0D0F12),
        secondaryContainer = Color(0xFF1F232B),
        onSecondaryContainer = Color(0xFFF3F4F6),
        tertiary = Color(0xFF8AB4D8),
        onTertiary = Color(0xFF081421),
        outline = Color(0xFF2A2E39),
        outlineVariant = Color(0xFF1B1E26),
        outlineHighContrast = Color(0xFF7C8599),
      )
  }
