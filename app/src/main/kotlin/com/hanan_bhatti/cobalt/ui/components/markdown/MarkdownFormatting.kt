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

package com.hanan_bhatti.cobalt.ui.components.markdown

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.LinkInteractionListener
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import com.hanan_bhatti.cobalt.ui.theme.InlineCodeTint
import com.hanan_bhatti.cobalt.ui.theme.LinkBlue

import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

fun parseMarkdown(
    text: String,
    primaryColor: Color = LinkBlue,
    onLinkClick: ((String) -> Unit)? = null,
    codeFontFamily: FontFamily = FontFamily.Monospace
): AnnotatedString {
    return buildAnnotatedString {
        val lines = text.split("\n")
        lines.forEachIndexed { i, line ->
            val trimmed = line.trimStart()
            when {
                trimmed.startsWith("# ") -> {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 1.20.em)) {
                        append(line.replaceFirst("# ", ""))
                    }
                }
                trimmed.startsWith("## ") -> {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 1.10.em)) {
                        append(line.replaceFirst("## ", ""))
                    }
                }
                trimmed.startsWith("### ") -> {
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, fontSize = 1.03.em)) {
                        append(line.replaceFirst("### ", ""))
                    }
                }
                else -> {
                    var currentIndex = 0
                    val regex = Regex("\\*\\*(.*?)\\*\\*|\\*(.*?)\\*|`(.*?)`|\\[(.*?)\\]\\((.*?)\\)|(?:^|\\s*)([\\-\\*]\\s+.*)|(https?://[\\w\\d\\-_\\?\\.\\/\\=\\+&%#]+)")
                    val matches = regex.findAll(line)
                    
                    for (match in matches) {
                        append(line.substring(currentIndex, match.range.first))
                        
                        if (match.groups[1] != null) {
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(match.groups[1]!!.value) }
                        } else if (match.groups[2] != null) {
                            withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(match.groups[2]!!.value) }
                        } else if (match.groups[3] != null) {
                            withStyle(SpanStyle(background = InlineCodeTint, fontFamily = codeFontFamily)) { 
                                append(match.groups[3]!!.value) 
                            }
                        } else if (match.groups[4] != null && match.groups[5] != null) {
                            val linkText = match.groups[4]!!.value
                            val url = match.groups[5]!!.value
                            val linkStyles = TextLinkStyles(
                                style = SpanStyle(color = primaryColor, textDecoration = TextDecoration.Underline, fontWeight = FontWeight.SemiBold)
                            )
                            val linkListener = onLinkClick?.let { onClick ->
                                LinkInteractionListener { annotation ->
                                    val target = (annotation as? LinkAnnotation.Url)?.url ?: url
                                    onClick(target)
                                }
                            }
                            withLink(LinkAnnotation.Url(url = url, styles = linkStyles, linkInteractionListener = linkListener)) {
                                append(linkText)
                            }
                        } else if (match.groups[6] != null) {
                            val itemText = match.groups[6]!!.value
                            val formattedItemText = itemText.replaceFirst(Regex("\\s*[\\-\\*]\\s+"), "• ")
                            append(formattedItemText)
                        } else if (match.groups[7] != null) {
                            val url = match.groups[7]!!.value
                            val linkStyles = TextLinkStyles(
                                style = SpanStyle(color = primaryColor, textDecoration = TextDecoration.Underline, fontWeight = FontWeight.SemiBold)
                            )
                            val linkListener = onLinkClick?.let { onClick ->
                                LinkInteractionListener { annotation ->
                                    val target = (annotation as? LinkAnnotation.Url)?.url ?: url
                                    onClick(target)
                                }
                            }
                            withLink(LinkAnnotation.Url(url = url, styles = linkStyles, linkInteractionListener = linkListener)) {
                                append(url)
                            }
                        }
                        currentIndex = match.range.last + 1
                    }
                    append(line.substring(currentIndex))
                }
            }
            if (i < lines.size - 1) {
                append("\n")
            }
        }
    }
}

/** Edit mode is literal Markdown except Cobalt item mentions, which render as clean `@Title` chips. */
class MarkdownVisualTransformation(
    val primaryColor: Color = LinkBlue,
    val chipBackground: Color = primaryColor.copy(alpha = 0.14f)
) : VisualTransformation {
    override fun filter(text: AnnotatedString) =
        com.hanan_bhatti.cobalt.notes.CobaltMentionParser.buildEditorVisualTransform(
            original = text,
            primaryColor = primaryColor,
            chipBackground = chipBackground
        )
}
