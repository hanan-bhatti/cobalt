/*
 * Cobalt - A universal capture and personal knowledge archive
 * Copyright (C) 2026 Hanan Bhatti
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

 package com.hanan_bhatti.cobalt.ui.theme

 import android.app.WallpaperManager
 import android.content.Context
 import android.os.Build
 import androidx.compose.foundation.isSystemInDarkTheme
 import androidx.compose.material3.ColorScheme
 import androidx.compose.material3.MaterialTheme
 import androidx.compose.material3.darkColorScheme
 import androidx.compose.material3.dynamicDarkColorScheme
 import androidx.compose.material3.dynamicLightColorScheme
 import androidx.compose.material3.lightColorScheme
 import androidx.compose.runtime.Composable
 import androidx.compose.runtime.CompositionLocalProvider
 import androidx.compose.runtime.staticCompositionLocalOf
 import androidx.compose.ui.graphics.Color
 import androidx.compose.ui.platform.LocalContext
 import com.materialkolor.PaletteStyle
 import com.materialkolor.dynamiccolor.ColorSpec
 import com.materialkolor.material3.dynamicColorScheme

 val LocalIsDarkTheme = staticCompositionLocalOf { false }
 val LocalColorTheme = staticCompositionLocalOf { AppColorTheme.CLASSIC_ORANGE }
 val LocalDynamicColorVariant = staticCompositionLocalOf { DynamicColorVariant.SYSTEM }

 enum class AppColorTheme(val key: String) {
     CLASSIC_ORANGE("classic_orange"),
     STONE_COBALT("stone_cobalt"),
     ;

     companion object {
         fun fromKey(key: String?): AppColorTheme =
             entries.firstOrNull { it.key == key } ?: CLASSIC_ORANGE
     }
 }

 enum class DynamicColorVariant(
     val key: String,
     val paletteStyle: PaletteStyle?,
 ) {
     SYSTEM("system", null),
     VIBRANT("vibrant", PaletteStyle.Vibrant),
     EXPRESSIVE("expressive", PaletteStyle.Expressive),
     FRUIT_SALAD("fruit_salad", PaletteStyle.FruitSalad),
     MONOCHROME("monochrome", PaletteStyle.Monochrome),
     ;

     companion object {
         fun fromKey(key: String?): DynamicColorVariant =
             entries.firstOrNull { it.key == key } ?: SYSTEM
     }
 }

 @Composable
 fun isAppInDarkTheme(): Boolean = LocalIsDarkTheme.current

 // Color definitions
 val DarkColorScheme = darkColorScheme(
     primary = PrimaryDark,
     onPrimary = OnPrimaryDark,
     primaryContainer = PrimaryContainerDark,
     onPrimaryContainer = OnPrimaryContainerDark,
     secondary = SecondaryDark,
     onSecondary = OnSecondaryDark,
     secondaryContainer = SecondaryContainerDark,
     onSecondaryContainer = OnSecondaryContainerDark,
     tertiary = TertiaryDark,
     onTertiary = OnTertiaryDark,
     tertiaryContainer = TertiaryContainerDark,
     onTertiaryContainer = OnTertiaryContainerDark,
     background = BackgroundDark,
     onBackground = OnBackgroundDark,
     surface = SurfaceDark,
     onSurface = OnSurfaceDark,
     surfaceVariant = SurfaceVariantDark,
     onSurfaceVariant = OnSurfaceVariantDark,
     surfaceContainerLowest = SurfaceContainerLowestDark,
     surfaceContainer = SurfaceContainerDark,
     surfaceContainerHigh = SurfaceContainerHighDark,
     surfaceContainerHighest = SurfaceContainerHighestDark,
     surfaceContainerLow = SurfaceContainerLowDark,
     outline = OutlineDark,
     outlineVariant = OutlineVariantDark,
     inverseSurface = Surface,
     inverseOnSurface = OnSurface,
     inversePrimary = Primary
 )

 // Light theme colors
 val LightColorScheme = lightColorScheme(
     primary = Primary,
     onPrimary = OnPrimary,
     primaryContainer = PrimaryContainer,
     onPrimaryContainer = OnPrimaryContainer,
     secondary = Secondary,
     onSecondary = OnSecondary,
     secondaryContainer = SecondaryContainer,
     onSecondaryContainer = OnSecondaryContainer,
     tertiary = Tertiary,
     onTertiary = OnTertiary,
     tertiaryContainer = TertiaryContainer,
     onTertiaryContainer = OnTertiaryContainer,
     background = Background,
     onBackground = OnBackground,
     surface = Surface,
     onSurface = OnSurface,
     surfaceVariant = SurfaceVariant,
     onSurfaceVariant = OnSurfaceVariant,
     surfaceContainerLowest = SurfaceContainerLowestLight,
     surfaceContainer = SurfaceContainerLight,
     surfaceContainerHigh = SurfaceContainerHighLight,
     surfaceContainerHighest = SurfaceContainerHighestLight,
     surfaceContainerLow = SurfaceContainerLowLight,
     outline = Outline,
     outlineVariant = OutlineVariant,
     inverseSurface = SurfaceDark,
     inverseOnSurface = OnSurfaceDark,
     inversePrimary = PrimaryDark
 )

 val StoneDarkColorScheme = darkColorScheme(
     primary = StonePrimaryDark,
     onPrimary = StoneOnPrimaryDark,
     primaryContainer = StonePrimaryContainerDark,
     onPrimaryContainer = StoneOnPrimaryContainerDark,
     secondary = StoneSecondaryDark,
     onSecondary = StoneOnSecondaryDark,
     secondaryContainer = StoneSecondaryContainerDark,
     onSecondaryContainer = StoneOnSecondaryContainerDark,
     tertiary = StoneTertiaryDark,
     onTertiary = StoneOnTertiaryDark,
     tertiaryContainer = StoneTertiaryContainerDark,
     onTertiaryContainer = StoneOnTertiaryContainerDark,
     background = StoneBackgroundDark,
     onBackground = StoneOnBackgroundDark,
     surface = StoneBackgroundDark,
     onSurface = StoneOnBackgroundDark,
     surfaceVariant = StoneSurfaceContainerHighDark,
     onSurfaceVariant = StoneOnSurfaceVariantDark,
     surfaceContainerLowest = StoneSurfaceContainerLowestDark,
     surfaceContainerLow = StoneSurfaceContainerLowDark,
     surfaceContainer = StoneSurfaceContainerDark,
     surfaceContainerHigh = StoneSurfaceContainerHighDark,
     surfaceContainerHighest = StoneSurfaceContainerHighestDark,
     outline = StoneOutlineDark,
     outlineVariant = StoneOutlineVariantDark,
     inverseSurface = StoneBackgroundLight,
     inverseOnSurface = StoneOnBackgroundLight,
     inversePrimary = StonePrimaryLight
 )

 val StoneLightColorScheme = lightColorScheme(
     primary = StonePrimaryLight,
     onPrimary = StoneOnPrimaryLight,
     primaryContainer = StonePrimaryContainerLight,
     onPrimaryContainer = StoneOnPrimaryContainerLight,
     secondary = StoneSecondaryLight,
     onSecondary = StoneOnSecondaryLight,
     secondaryContainer = StoneSecondaryContainerLight,
     onSecondaryContainer = StoneOnSecondaryContainerLight,
     tertiary = StoneTertiaryLight,
     onTertiary = StoneOnTertiaryLight,
     tertiaryContainer = StoneTertiaryContainerLight,
     onTertiaryContainer = StoneOnTertiaryContainerLight,
     background = StoneBackgroundLight,
     onBackground = StoneOnBackgroundLight,
     surface = StoneBackgroundLight,
     onSurface = StoneOnBackgroundLight,
     surfaceVariant = StoneSurfaceContainerHighLight,
     onSurfaceVariant = StoneOnSurfaceVariantLight,
     surfaceContainerLowest = StoneSurfaceContainerLowestLight,
     surfaceContainerLow = StoneSurfaceContainerLowLight,
     surfaceContainer = StoneSurfaceContainerLight,
     surfaceContainerHigh = StoneSurfaceContainerHighLight,
     surfaceContainerHighest = StoneSurfaceContainerHighestLight,
     outline = StoneOutlineLight,
     outlineVariant = StoneOutlineVariantLight,
     inverseSurface = StoneBackgroundDark,
     inverseOnSurface = StoneOnBackgroundDark,
     inversePrimary = StonePrimaryDark
 )

 fun extractWallpaperSeed(context: Context): Color {
     runCatching {
         if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
             WallpaperManager.getInstance(context)
                 .getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
                 ?.primaryColor
                 ?.toArgb()
                 ?.let { return Color(it) }
         }
     }
     return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
         runCatching { dynamicLightColorScheme(context).primary }.getOrDefault(Primary)
     } else {
         Primary
     }
 }

 fun resolveAppColorScheme(
     context: Context,
     darkTheme: Boolean,
     dynamicColor: Boolean,
     colorTheme: AppColorTheme = AppColorTheme.CLASSIC_ORANGE,
     dynamicColorVariant: DynamicColorVariant = DynamicColorVariant.SYSTEM,
 ): ColorScheme {
     if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
         val style = dynamicColorVariant.paletteStyle
         return if (style == null) {
             if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
         } else {
             dynamicColorScheme(
                 seedColor = extractWallpaperSeed(context),
                 isDark = darkTheme,
                 style = style,
                 specVersion = ColorSpec.SpecVersion.SPEC_2026,
             )
         }
     }
     return when (colorTheme) {
         AppColorTheme.CLASSIC_ORANGE -> if (darkTheme) DarkColorScheme else LightColorScheme
         AppColorTheme.STONE_COBALT -> if (darkTheme) StoneDarkColorScheme else StoneLightColorScheme
     }
 }

 @Composable
 fun CobaltTheme(
     darkTheme: Boolean = false,
     dynamicColor: Boolean = false,
     colorTheme: AppColorTheme = AppColorTheme.CLASSIC_ORANGE,
     dynamicColorVariant: DynamicColorVariant = DynamicColorVariant.SYSTEM,
     typographyPrefs: com.hanan_bhatti.cobalt.data.model.TypographyPrefs = com.hanan_bhatti.cobalt.data.model.TypographyPrefs.DEFAULT,
     content: @Composable () -> Unit,
 ) {
     val context = LocalContext.current
     val colorScheme = resolveAppColorScheme(
         context = context,
         darkTheme = darkTheme,
         dynamicColor = dynamicColor,
         colorTheme = colorTheme,
         dynamicColorVariant = dynamicColorVariant,
     )
     val cobaltTypography = CobaltTypography.fromPrefs(typographyPrefs)
     val appTypography = cobaltTypography.toMaterialTypography(Typography)
     MaterialTheme(colorScheme = colorScheme, typography = appTypography, shapes = CobaltShapes) {
         CompositionLocalProvider(
             LocalIsDarkTheme provides darkTheme,
             LocalColorTheme provides colorTheme,
             LocalDynamicColorVariant provides dynamicColorVariant,
         ) {
             CobaltTypographyProvider(typography = cobaltTypography) {
                 com.hanan_bhatti.cobalt.ui.components.notes.CobaltSelectionMenuHost(content)
             }
         }
     }
 }
