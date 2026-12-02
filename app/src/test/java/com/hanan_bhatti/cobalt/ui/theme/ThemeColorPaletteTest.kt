package com.hanan_bhatti.cobalt.ui.theme

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.hanan_bhatti.cobalt.data.repository.SettingsRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ThemeColorPaletteTest {

    @Test
    fun `enum keys round trip and fall back to defaults`() {
        assertEquals(AppColorTheme.CLASSIC_ORANGE, AppColorTheme.fromKey(null))
        assertEquals(AppColorTheme.CLASSIC_ORANGE, AppColorTheme.fromKey("unknown"))
        assertEquals(AppColorTheme.STONE_COBALT, AppColorTheme.fromKey(AppColorTheme.STONE_COBALT.key))

        assertEquals(DynamicColorVariant.SYSTEM, DynamicColorVariant.fromKey(null))
        assertEquals(DynamicColorVariant.SYSTEM, DynamicColorVariant.fromKey("unknown"))
        assertEquals(DynamicColorVariant.EXPRESSIVE, DynamicColorVariant.fromKey(DynamicColorVariant.EXPRESSIVE.key))
        assertEquals(DynamicColorVariant.MONOCHROME, DynamicColorVariant.fromKey(DynamicColorVariant.MONOCHROME.key))
    }

    @Test
    fun `settings repository helpers persist theme and wallpaper variant`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("cobalt_settings_test", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()

        assertEquals(AppColorTheme.CLASSIC_ORANGE, SettingsRepository.readColorTheme(prefs))
        assertEquals(DynamicColorVariant.SYSTEM, SettingsRepository.readDynamicColorVariant(prefs))

        prefs.edit()
            .putString(SettingsRepository.KEY_COLOR_THEME, AppColorTheme.STONE_COBALT.key)
            .putString(SettingsRepository.KEY_DYNAMIC_COLOR_VARIANT, DynamicColorVariant.VIBRANT.key)
            .commit()

        assertEquals(AppColorTheme.STONE_COBALT, SettingsRepository.readColorTheme(prefs))
        assertEquals(DynamicColorVariant.VIBRANT, SettingsRepository.readDynamicColorVariant(prefs))
    }

    @Test
    fun `static built-in themes resolve expected primary and surface tokens`() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        val classicLight = resolveAppColorScheme(context, darkTheme = false, dynamicColor = false, colorTheme = AppColorTheme.CLASSIC_ORANGE)
        assertEquals(Primary, classicLight.primary)
        assertEquals(Background, classicLight.background)

        val stoneLight = resolveAppColorScheme(context, darkTheme = false, dynamicColor = false, colorTheme = AppColorTheme.STONE_COBALT)
        assertEquals(StonePrimaryLight, stoneLight.primary)
        assertEquals(StoneBackgroundLight, stoneLight.background)

        val stoneDark = resolveAppColorScheme(context, darkTheme = true, dynamicColor = false, colorTheme = AppColorTheme.STONE_COBALT)
        assertEquals(StonePrimaryDark, stoneDark.primary)
        assertEquals(StoneBackgroundDark, stoneDark.background)
    }

    @Test
    fun `material kolor 6_1_0 spec 2026 variants generate distinct schemes at runtime`() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        val vibrant = resolveAppColorScheme(
            context = context,
            darkTheme = false,
            dynamicColor = true,
            dynamicColorVariant = DynamicColorVariant.VIBRANT,
        )
        val expressive = resolveAppColorScheme(
            context = context,
            darkTheme = false,
            dynamicColor = true,
            dynamicColorVariant = DynamicColorVariant.EXPRESSIVE,
        )
        val fruitSalad = resolveAppColorScheme(
            context = context,
            darkTheme = true,
            dynamicColor = true,
            dynamicColorVariant = DynamicColorVariant.FRUIT_SALAD,
        )
        val mono = resolveAppColorScheme(
            context = context,
            darkTheme = false,
            dynamicColor = true,
            dynamicColorVariant = DynamicColorVariant.MONOCHROME,
        )

        assertNotEquals(vibrant.primary, mono.primary)
        assertNotEquals(expressive.primary, fruitSalad.primary)
    }
}
