package com.hanan_bhatti.cobalt.data.repository

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.hanan_bhatti.cobalt.BuildConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SettingsRepositoryUpgradeTest {

    @Test
    fun `upgrade from v2_3_0 without last_seen_version_code does not throw`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("cobalt_settings", Context.MODE_PRIVATE)
        prefs.edit()
            .clear()
            .putString("theme_mode", "dark")
            .putBoolean("floating_ocr_enabled", true)
            .commit()

        val repository = SettingsRepository(context)

        assertTrue(repository.seenWhatsNewKeys.value.isEmpty())
        assertEquals(BuildConfig.VERSION_CODE, prefs.getInt("last_seen_version_code", -1))
    }

    @Test
    fun `upgrade from older last_seen_version_code does not throw`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("cobalt_settings", Context.MODE_PRIVATE)
        prefs.edit()
            .clear()
            .putInt("last_seen_version_code", BuildConfig.VERSION_CODE - 1)
            .putStringSet("seen_whats_new_keys", setOf("old_key"))
            .commit()

        val repository = SettingsRepository(context)

        assertTrue(repository.seenWhatsNewKeys.value.isEmpty())
        assertEquals(BuildConfig.VERSION_CODE, prefs.getInt("last_seen_version_code", -1))
    }
}
