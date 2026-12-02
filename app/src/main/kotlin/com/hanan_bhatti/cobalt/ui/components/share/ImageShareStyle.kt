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

package com.hanan_bhatti.cobalt.ui.components.share

import androidx.annotation.StringRes
import com.hanan_bhatti.cobalt.R
import com.hanan_bhatti.cobalt.ui.components.common.labelResource

/**
 * Visual styles available for exporting and sharing saved image items.
 */
enum class ImageShareStyle(@StringRes val labelResource: Int) {
    POLAROID(R.string.share_style_polaroid),
    MINIMAL(R.string.share_style_minimal)
}
