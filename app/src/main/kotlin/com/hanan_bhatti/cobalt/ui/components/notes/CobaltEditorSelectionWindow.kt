package com.hanan_bhatti.cobalt.ui.components.notes

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.positionInWindow
import com.hanan_bhatti.cobalt.R
import io.github.rosemoe.sora.widget.CodeEditor
import io.github.rosemoe.sora.widget.component.EditorTextActionWindow

/** Keep Sora's selection/handle lifecycle, but render actions in the app's shared menu. */
internal class CobaltEditorSelectionWindow(
    private val source: CodeEditor,
    controller: CobaltSelectionController,
    var format: (String) -> Unit
) : EditorTextActionWindow(source) {
    // The superclass can call virtual methods during construction.
    private var host: CobaltSelectionController? = null
    init { host = controller }
    override fun isShowing(): Boolean = host?.owns(this) == true
    override fun dismiss() { host?.hide(this) }
    override fun displayWindow() {
        val controller = host ?: return
        if (!isEnabled || !source.isAttachedToWindow || !source.hasFocus()) return
        val location = IntArray(2)
        source.getLocationInWindow(location)
        val cursor = source.cursor
        val left = if (cursor.isSelected) source.leftHandleDescriptor.position else source.insertHandleDescriptor.position
        val right = if (cursor.isSelected) source.rightHandleDescriptor.position else left
        val top = minOf(left.top, right.top).coerceIn(0f, source.height.toFloat())
        val bottom = maxOf(left.bottom, right.bottom).coerceIn(top, source.height.toFloat())
        val bounds = Rect(location[0].toFloat(), location[1] + top,
            location[0] + source.width.toFloat(), location[1] + bottom)
        controller.show(this, { bounds.translate(-it.positionInWindow()) }, {
            buildList {
                fun action(label: Int, icon: Int, formatting: Boolean = false, run: () -> Unit) {
                    add(SelectionAction(label, icon, formatting = formatting) { run(); dismiss() })
                }
                if (source.isEditable && source.cursor.isSelected) action(R.string.editor_action_cut, R.drawable.ic_custom_cut, run = source::cutText)
                if (source.cursor.isSelected) action(R.string.editor_action_copy, R.drawable.ic_custom_copy, run = source::copyText)
                if (source.isEditable) action(R.string.editor_action_paste, R.drawable.ic_custom_paste, run = source::pasteText)
                add(SelectionAction(R.string.editor_action_select_all, R.drawable.ic_custom_select_all, run = source::selectAll))
                if (source.isEditable) {
                    addAll(noteFormattingActions(controller) { format(it); dismiss() })
                    if (source.canUndo()) action(R.string.editor_action_undo, R.drawable.ic_custom_undo, formatting = true) { format("undo") }
                    if (source.canRedo()) action(R.string.editor_action_redo, R.drawable.ic_custom_redo, formatting = true) { format("redo") }
                }
            }
        })
    }
}

internal fun CodeEditor.useCobaltSelectionMenu(controller: CobaltSelectionController?, format: (String) -> Unit) {
    if (controller == null) return
    val existing = getComponent(EditorTextActionWindow::class.java)
    if (existing is CobaltEditorSelectionWindow) existing.format = format
    else replaceComponent(EditorTextActionWindow::class.java, CobaltEditorSelectionWindow(this, controller, format))
}
