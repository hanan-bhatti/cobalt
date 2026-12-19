package com.hanan_bhatti.cobalt.backup

import com.hanan_bhatti.cobalt.R

import android.content.Context
import org.json.JSONArray

/** An explicit portable allowlist. Credentials, permissions, work IDs and crash/migration state never leave the phone. */
object BackupPreferences {
    val groups = listOf("Appearance", "Text and reading", "Folders and layout", "Reminders", "Side dock", "Screening")
    private val keys = mapOf(
        "Appearance" to setOf("theme_mode", "dynamic_color", "force_disable_blur", "blur_radius", "blur_opacity", "hide_recents"),
        "Text and reading" to setOf("pref_use_custom_font", "pref_apply_to_app_ui", "pref_text_font", "pref_code_font", "pref_font_size", "pref_font_weight", "pref_line_height", "pref_letter_spacing", "pref_paragraph_spacing", "pref_typography_preset", "floating_scrollbar_enabled", "floating_scrollbar_notes", "floating_scrollbar_home", "floating_scrollbar_media_hub"),
        "Folders and layout" to setOf("profile_archive_style", "folder_ranking_enabled", "is_list_view", "folder_is_grid_view", "image_gallery_is_grid", "recent_captures_expanded", "home_sort_order", "media_hub_sort_order", "security_full_app_lock", "security_lock_timeout_ms", "security_hide_locked_items", "security_encrypt_large_videos", "security_locked_folders", "security_locked_categories"),
        "Side dock" to setOf("floating_ocr_enabled", "edge_panel_height", "edge_panel_thickness", "edge_panel_opacity", "edge_panel_side", "edge_panel_y_percent", "edge_panel_anim_preset", "edge_panel_anim_stiffness", "edge_panel_anim_damping")
    )
    private val reminderKeys = setOf("reminders_enabled", "reminders_delivery_hour", "reminders_delivery_minute", "reminders_inactivity_threshold", "reminders_prioritize_active_folders", "reminders_include_weekends")
    private val screeningKeys = setOf("enabled", "hour", "minute", "weekends")
    val files = listOf("cobalt_settings", "cobalt_prefs", "cobalt_screening", "cobalt_adaptive_reminders")
    fun export(context: Context, selected: Set<String>): Map<String, Map<String, BackupPreference>> {
        val allowed = selected.flatMap { keys[it].orEmpty() }.toSet()
        return files.associateWith { file ->
            val permitted = when(file) { "cobalt_screening" -> if ("Screening" in selected) screeningKeys else emptySet()
                "cobalt_adaptive_reminders" -> if ("Reminders" in selected) reminderKeys else emptySet()
                else -> allowed }
            context.getSharedPreferences(file, Context.MODE_PRIVATE).all.filterKeys { it in permitted }.mapNotNull { (key,value) -> encode(value)?.let { key to it } }.toMap()
        }.filterValues { it.isNotEmpty() }
    }
    fun restore(context: Context, input: Map<String, Map<String, BackupPreference>>, selected: Set<String>) {
        validate(input,groups.toSet())
        val allowed = selected.flatMap { keys[it].orEmpty() }.toSet()
        input.forEach { (file,values) ->
            require(file in files)
            val permitted = when(file) { "cobalt_screening" -> if ("Screening" in selected) screeningKeys else emptySet()
                "cobalt_adaptive_reminders" -> if ("Reminders" in selected) reminderKeys else emptySet()
                else -> allowed }
            val editor = context.getSharedPreferences(file, Context.MODE_PRIVATE).edit()
            values.filterKeys { it in permitted }.forEach { (key,value) ->
                require(key in permitted && value.value.length <= 65536)
                when(value.type) { "string" -> editor.putString(key,value.value); "boolean" -> { require(value.value in setOf("true","false")); editor.putBoolean(key,value.value.toBoolean()) }
                    "int" -> editor.putInt(key,value.value.toInt()); "long" -> editor.putLong(key,value.value.toLong()); "float" -> editor.putFloat(key,value.value.toFloat().also { require(it.isFinite()) })
                    "set" -> { val array=JSONArray(value.value); require(array.length()<=1000); editor.putStringSet(key,(0 until array.length()).map { array.getString(it) }.toSet()) }
                    else -> throw BackupStateException(R.string.backup_pref_unsupported) }
            }
            check(editor.commit()) { throw BackupStateException(R.string.backup_pref_restore_failed) }
        }
    }
    fun validate(input:Map<String,Map<String,BackupPreference>>,selected:Set<String>) {
        val allowed=selected.flatMap {keys[it].orEmpty()}.toSet()
        input.forEach {(file,values)->
            require(file in files)
            val permitted=when(file){"cobalt_screening"->if("Screening" in selected)screeningKeys else emptySet()
                "cobalt_adaptive_reminders"->if("Reminders" in selected)reminderKeys else emptySet();else->allowed}
            values.forEach {(key,value)->
                require(key in permitted && value.value.length<=65536)
                when(value.type){"string"->Unit;"boolean"->require(value.value in setOf("true","false"));"int"->value.value.toInt();"long"->value.value.toLong();"float"->require(value.value.toFloat().isFinite())
                    "set"->{val array=JSONArray(value.value);require(array.length()<=1000);repeat(array.length()){array.getString(it)}};else->throw BackupStateException(R.string.backup_pref_unsupported)}
            }
        }
    }
    private fun encode(value: Any?): BackupPreference? = when(value) {
        is String -> if(value.length<=65536) BackupPreference("string",value) else null
        is Boolean -> BackupPreference("boolean",value.toString())
        is Int -> BackupPreference("int",value.toString()); is Long -> BackupPreference("long",value.toString())
        is Float -> BackupPreference("float",value.toString()); is Set<*> -> BackupPreference("set",JSONArray(value.filterIsInstance<String>().sorted()).toString())
        else -> null
    }
}
