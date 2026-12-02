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

package com.hanan_bhatti.cobalt.util

import android.app.LocaleManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.res.AssetManager
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import com.hanan_bhatti.cobalt.CobaltSideDockService
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.widget.WidgetUpdater
import org.xmlpull.v1.XmlPullParser
import java.util.Locale

data class SupportedAppLanguage(
    val tag: String,
    val nativeName: String,
    val displayName: String,
)

data class ResolvedAppLanguage(
    val selectedKey: String,
    val effectiveTag: String,
    val systemLanguageTag: String,
    val systemLanguageSupported: Boolean,
)

data class AppLanguageStatus(
    val selectedKey: String,
    val effectiveTag: String,
    val effectiveNativeName: String,
    val systemLanguageName: String,
    val systemLanguageSupported: Boolean,
    val supportedLanguages: List<SupportedAppLanguage>,
)

/**
 * Manages Cobalt's per-app language preference across Android 7–17+.
 * When "system" is selected, matches the device's system language against supported
 * app translations and falls back cleanly to English ("en") when absent.
 */
object AppLanguageManager {
    const val SYSTEM_LANGUAGE_KEY = "system"
    const val FALLBACK_LANGUAGE_TAG = "en"
    const val PREFS_NAME = "cobalt_settings"
    const val KEY_APP_LANGUAGE = "app_language"

    private const val ANDROID_NS = "http://schemas.android.com/apk/res/android"

    fun supportedLanguageTags(context: Context): List<String> {
        val parsed = buildList {
            runCatching {
                context.resources.getXml(R.xml.locales_config).use { parser ->
                    var event = parser.eventType
                    while (event != XmlPullParser.END_DOCUMENT) {
                        if (event == XmlPullParser.START_TAG && parser.name == "locale") {
                            val tag = parser.getAttributeValue(ANDROID_NS, "name")
                                ?.trim()
                                ?.takeIf { it.isNotEmpty() }
                            if (tag != null) add(tag)
                        }
                        event = parser.next()
                    }
                }
            }
        }.distinct()
        return if (parsed.any { it.equals(FALLBACK_LANGUAGE_TAG, ignoreCase = true) }) {
            parsed
        } else {
            listOf(FALLBACK_LANGUAGE_TAG) + parsed
        }
    }

    fun readSelectedKey(context: Context): String {
        val supported = supportedLanguageTags(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val lm = runCatching { context.getSystemService(LocaleManager::class.java) }.getOrNull()
            if (lm != null) {
                val appLocales = runCatching { lm.applicationLocales }.getOrNull()
                if (appLocales != null) {
                    if (appLocales.isEmpty) return SYSTEM_LANGUAGE_KEY
                    for (i in 0 until appLocales.size()) {
                        val matched = matchSupportedTag(appLocales[i].toLanguageTag(), supported)
                        if (matched != null) return matched
                    }
                    return FALLBACK_LANGUAGE_TAG
                }
            }
        }
        val stored = runCatching {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_APP_LANGUAGE, SYSTEM_LANGUAGE_KEY)
        }.getOrNull()?.trim()
        return when {
            stored.isNullOrEmpty() || stored == SYSTEM_LANGUAGE_KEY -> SYSTEM_LANGUAGE_KEY
            else -> matchSupportedTag(stored, supported) ?: FALLBACK_LANGUAGE_TAG
        }
    }

    fun getStatus(context: Context): AppLanguageStatus {
        val selectedKey = readSelectedKey(context)
        val supportedTags = supportedLanguageTags(context)
        val deviceTags = deviceSystemLocaleTags()
        val resolved = resolveLanguageSelection(selectedKey, deviceTags, supportedTags)
        val effectiveLocale = Locale.forLanguageTag(resolved.effectiveTag)
        val displayLocale = effectiveLocale
        val systemLocale = Locale.forLanguageTag(resolved.systemLanguageTag)
        val entries = supportedTags.map { tag ->
            val locale = Locale.forLanguageTag(tag)
            SupportedAppLanguage(
                tag = tag,
                nativeName = formatDisplayName(locale, locale),
                displayName = formatDisplayName(locale, displayLocale),
            )
        }
        return AppLanguageStatus(
            selectedKey = resolved.selectedKey,
            effectiveTag = resolved.effectiveTag,
            effectiveNativeName = formatDisplayName(effectiveLocale, effectiveLocale),
            systemLanguageName = formatDisplayName(systemLocale, displayLocale),
            systemLanguageSupported = resolved.systemLanguageSupported,
            supportedLanguages = entries,
        )
    }

    fun applySelection(context: Context, key: String): String {
        val supported = supportedLanguageTags(context)
        val normalized = if (key == SYSTEM_LANGUAGE_KEY) {
            SYSTEM_LANGUAGE_KEY
        } else {
            matchSupportedTag(key, supported) ?: FALLBACK_LANGUAGE_TAG
        }
        runCatching {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_APP_LANGUAGE, normalized)
                .apply()
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching {
                val lm = context.getSystemService(LocaleManager::class.java)
                lm?.applicationLocales = if (normalized == SYSTEM_LANGUAGE_KEY) {
                    LocaleList.getEmptyLocaleList()
                } else {
                    LocaleList.forLanguageTags(normalized)
                }
            }
        }
        val resolved = resolveLanguageSelection(normalized, deviceSystemLocaleTags(), supported)
        Locale.setDefault(Locale.forLanguageTag(resolved.effectiveTag))
        val wrapped = wrapContext(context.applicationContext ?: context)
        runCatching { WidgetUpdater.update(wrapped) }
        runCatching {
            val dockEnabled = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean("floating_ocr_enabled", false)
            if (dockEnabled && com.hanan_bhatti.cobalt.util.PermissionUtils.hasOverlayPermission(context)) {
                context.startService(
                    Intent(context, CobaltSideDockService::class.java).apply {
                        action = CobaltSideDockService.ACTION_REFRESH_THEME
                    }
                )
            }
        }
        return normalized
    }

    fun wrapContext(base: Context): Context {
        val selected = readSelectedKey(base)
        val supported = supportedLanguageTags(base)
        val resolved = resolveLanguageSelection(selected, deviceSystemLocaleTags(), supported)
        val targetLocale = Locale.forLanguageTag(resolved.effectiveTag)
        Locale.setDefault(targetLocale)

        val currentConfig = base.resources.configuration
        val currentLocale = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            currentConfig.locales[0]
        } else {
            @Suppress("DEPRECATION")
            currentConfig.locale
        }
        if (currentLocale?.toLanguageTag().equals(targetLocale.toLanguageTag(), ignoreCase = true)) {
            return base
        }

        val updatedConfig = Configuration(currentConfig)
        updatedConfig.setLocale(targetLocale)
        updatedConfig.setLayoutDirection(targetLocale)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            updatedConfig.setLocales(LocaleList(targetLocale))
        }
        return base.createConfigurationContext(updatedConfig)
    }

    /**
     * Wraps a Context (preserving its baseContext / Activity chain) with localized [Resources]
     * so live Jetpack Compose UI updates immediately without recreating the Activity window.
     */
    fun wrapContextPreservingBase(base: Context, keyOverride: String? = null): Context {
        val selected = keyOverride ?: readSelectedKey(base)
        val supported = supportedLanguageTags(base)
        val resolved = resolveLanguageSelection(selected, deviceSystemLocaleTags(), supported)
        val targetLocale = Locale.forLanguageTag(resolved.effectiveTag)
        Locale.setDefault(targetLocale)

        val updatedConfig = Configuration(base.resources.configuration).apply {
            setLocale(targetLocale)
            setLayoutDirection(targetLocale)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                setLocales(LocaleList(targetLocale))
            }
        }
        val configContext = base.createConfigurationContext(updatedConfig)
        return LocalizedResourcesContextWrapper(base, configContext.resources)
    }

    fun previewTarget(context: Context, key: String): Pair<String, String> {
        val supported = supportedLanguageTags(context)
        val resolved = resolveLanguageSelection(key, deviceSystemLocaleTags(), supported)
        val locale = Locale.forLanguageTag(resolved.effectiveTag)
        return badgeCodeForTag(resolved.effectiveTag) to formatDisplayName(locale, locale)
    }

    fun badgeCodeForTag(tag: String): String = when {
        tag.equals("pt-BR", ignoreCase = true) -> "PT-BR"
        else -> tag.substringBefore('-').uppercase(Locale.ROOT)
    }

    private class LocalizedResourcesContextWrapper(
        base: Context,
        private val localizedResources: Resources,
    ) : ContextWrapper(base) {
        override fun getResources(): Resources = localizedResources
        override fun getAssets(): AssetManager = localizedResources.assets
        override fun createConfigurationContext(overrideConfiguration: Configuration): Context =
            baseContext.createConfigurationContext(overrideConfiguration)
    }

    internal fun resolveLanguageSelection(
        selectedKey: String,
        deviceLocaleTags: List<String>,
        supportedTags: List<String>,
    ): ResolvedAppLanguage {
        val available = if (supportedTags.isEmpty()) listOf(FALLBACK_LANGUAGE_TAG) else supportedTags
        val fallback = matchSupportedTag(FALLBACK_LANGUAGE_TAG, available) ?: available.first()
        val matchedSystemTag = deviceLocaleTags.firstNotNullOfOrNull { matchSupportedTag(it, available) }
        val primarySystemTag = deviceLocaleTags.firstOrNull()?.takeIf { it.isNotBlank() } ?: fallback

        if (selectedKey == SYSTEM_LANGUAGE_KEY || selectedKey.isBlank()) {
            return ResolvedAppLanguage(
                selectedKey = SYSTEM_LANGUAGE_KEY,
                effectiveTag = matchedSystemTag ?: fallback,
                systemLanguageTag = primarySystemTag,
                systemLanguageSupported = matchedSystemTag != null,
            )
        }

        val explicitMatch = matchSupportedTag(selectedKey, available)
        return ResolvedAppLanguage(
            selectedKey = explicitMatch ?: fallback,
            effectiveTag = explicitMatch ?: fallback,
            systemLanguageTag = primarySystemTag,
            systemLanguageSupported = matchedSystemTag != null,
        )
    }

    internal fun matchSupportedTag(candidateTag: String, supportedTags: List<String>): String? {
        val normalized = candidateTag.replace('_', '-').trim()
        if (normalized.isEmpty()) return null
        supportedTags.firstOrNull { it.equals(normalized, ignoreCase = true) }?.let { return it }
        val baseLang = normalized.substringBefore('-').lowercase(Locale.ROOT)
        return supportedTags.firstOrNull {
            it.replace('_', '-').substringBefore('-').lowercase(Locale.ROOT) == baseLang
        }
    }

    private fun deviceSystemLocaleTags(): List<String> {
        val sysLocales = Resources.getSystem().configuration.locales
        return buildList {
            for (i in 0 until sysLocales.size()) {
                val tag = sysLocales[i].toLanguageTag()
                if (tag.isNotBlank()) add(tag)
            }
        }
    }

    private fun formatDisplayName(locale: Locale, inLocale: Locale): String {
        val raw = locale.getDisplayName(inLocale).ifBlank { locale.language }
        return raw.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(inLocale) else ch.toString()
        }
    }
}
