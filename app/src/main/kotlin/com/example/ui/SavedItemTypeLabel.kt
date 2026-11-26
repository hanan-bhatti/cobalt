package com.example.ui

import androidx.annotation.StringRes
import com.example.R
import com.example.data.model.SavedItemType

@get:StringRes
internal val SavedItemType.labelResource: Int
    get() = when (this) {
        SavedItemType.LINK -> R.string.settings_category_links
        SavedItemType.IMAGE -> R.string.settings_category_images
        SavedItemType.VIDEO -> R.string.settings_category_videos
        SavedItemType.CODE -> R.string.settings_category_code
        SavedItemType.TEXT -> R.string.settings_category_text
        SavedItemType.AUDIO -> R.string.settings_category_audio
        SavedItemType.MEDIA -> R.string.settings_category_media
    }
