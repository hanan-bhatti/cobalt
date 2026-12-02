package com.hanan_bhatti.cobalt.ui.components.common

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.data.model.SavedItemType
import com.hanan_bhatti.cobalt.ui.theme.CategoryAudio
import com.hanan_bhatti.cobalt.ui.theme.CategoryCode
import com.hanan_bhatti.cobalt.ui.theme.CategoryImage
import com.hanan_bhatti.cobalt.ui.theme.CategoryLink
import com.hanan_bhatti.cobalt.ui.theme.CategoryMedia
import com.hanan_bhatti.cobalt.ui.theme.CategoryText
import com.hanan_bhatti.cobalt.ui.theme.CategoryVideo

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

internal val SavedItemType.categoryColor: Color
    get() = when (this) {
        SavedItemType.LINK -> CategoryLink
        SavedItemType.IMAGE -> CategoryImage
        SavedItemType.VIDEO -> CategoryVideo
        SavedItemType.CODE -> CategoryCode
        SavedItemType.TEXT -> CategoryText
        SavedItemType.AUDIO -> CategoryAudio
        SavedItemType.MEDIA -> CategoryMedia
    }
