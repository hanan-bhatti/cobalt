package com.hanan_bhatti.cobalt.notes

import android.content.Context
import androidx.annotation.StringRes
import com.hanan_bhatti.cobalt.R

/** Expected editor failures carry a resource instead of exposing an exception message. */
internal class EditorEditFailure(@param:StringRes val resource: Int, vararg val arguments: Any) : IllegalArgumentException()

internal fun Exception.editorEditMessage(context: Context, @StringRes fallback: Int): String = when (this) {
    is EditorEditFailure -> context.getString(resource, *arguments)
    is EditorCapacityException -> context.getString(R.string.editor_capacity_limit)
    else -> context.getString(fallback)
}
