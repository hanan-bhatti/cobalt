package com.hanan_bhatti.cobalt.ui.components.archive

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.SemanticsModifierNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.invalidateMeasurement
import androidx.compose.ui.node.invalidateSemantics
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.clearTextSubstitution
import androidx.compose.ui.semantics.getTextLayoutResult
import androidx.compose.ui.semantics.isShowingTextSubstitution
import androidx.compose.ui.semantics.setTextSubstitution
import androidx.compose.ui.semantics.showTextSubstitution
import androidx.compose.ui.semantics.text
import androidx.compose.ui.semantics.textSubstitution
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import kotlin.math.roundToInt

internal val LocalEditorialPreviewMeasurer = compositionLocalOf<TextMeasurer?> { null }

@Composable
internal fun EditorialPreviewText(
    text: String,
    style: TextStyle,
    color: Color,
    maxLines: Int,
    modifier: Modifier = Modifier,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true
) {
    val measurer = LocalEditorialPreviewMeasurer.current
    if (measurer == null) {
        Text(text, modifier, color, softWrap = softWrap, maxLines = maxLines, overflow = overflow, style = style)
        return
    }

    Layout(
        content = {},
        modifier = modifier then EditorialPreviewTextElement(text, style, color, maxLines, overflow, softWrap, measurer),
        measurePolicy = EmptyTextContentMeasurePolicy
    )
}

private val EmptyTextContentMeasurePolicy = MeasurePolicy { _, constraints ->
    layout(constraints.minWidth, constraints.minHeight) {}
}

private data class EditorialPreviewTextElement(
    val text: String,
    val style: TextStyle,
    val color: Color,
    val maxLines: Int,
    val overflow: TextOverflow,
    val softWrap: Boolean,
    val measurer: TextMeasurer
) : ModifierNodeElement<EditorialPreviewTextNode>() {
    override fun create() = EditorialPreviewTextNode(this)
    override fun update(node: EditorialPreviewTextNode) = node.update(this)
    override fun InspectorInfo.inspectableProperties() {
        name = "editorialPreviewText"
    }
}

private class EditorialPreviewTextNode(
    private var spec: EditorialPreviewTextElement
) : Modifier.Node(), LayoutModifierNode, DrawModifierNode, SemanticsModifierNode {
    private var original = AnnotatedString(spec.text)
    private var replacement: AnnotatedString? = null
    private var showingReplacement = false
    private var layoutResult: TextLayoutResult? = null

    fun update(next: EditorialPreviewTextElement) {
        if (spec.text != next.text) {
            original = AnnotatedString(next.text)
            replacement = null
            showingReplacement = false
        }
        spec = next
    }

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val result = spec.measurer.measure(
            text = replacement?.takeIf { showingReplacement } ?: original,
            style = spec.style,
            overflow = spec.overflow,
            softWrap = spec.softWrap,
            maxLines = spec.maxLines,
            constraints = constraints,
            density = this,
            layoutDirection = layoutDirection
        )
        result.multiParagraph.intrinsics.hasStaleResolvedFonts
        if (layoutResult?.multiParagraph !== result.multiParagraph) invalidateDraw()
        layoutResult = result
        val placeable = measurable.measure(Constraints.fixed(result.size.width, result.size.height))
        return layout(
            result.size.width,
            result.size.height,
            mapOf(FirstBaseline to result.firstBaseline.roundToInt(), LastBaseline to result.lastBaseline.roundToInt())
        ) { placeable.place(0, 0) }
    }

    override fun ContentDrawScope.draw() {
        layoutResult?.let { drawText(it, color = spec.color) }
        drawContent()
    }

    override fun SemanticsPropertyReceiver.applySemantics() {
        text = original
        replacement?.let {
            textSubstitution = it
            isShowingTextSubstitution = showingReplacement
        }
        getTextLayoutResult { results ->
            val result = layoutResult ?: return@getTextLayoutResult false
            results.add(result)
        }
        setTextSubstitution {
            replacement = AnnotatedString(it.text)
            invalidateSubstitution()
            true
        }
        showTextSubstitution {
            if (replacement == null) return@showTextSubstitution false
            showingReplacement = it
            invalidateSubstitution()
            true
        }
        clearTextSubstitution {
            replacement = null
            showingReplacement = false
            invalidateSubstitution()
            true
        }
    }

    private fun invalidateSubstitution() {
        invalidateSemantics()
        invalidateMeasurement()
        invalidateDraw()
    }
}
