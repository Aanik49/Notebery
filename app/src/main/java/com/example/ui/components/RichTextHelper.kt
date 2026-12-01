package com.example.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.sp

object RichTextHelper {

    fun wrapSelection(value: TextFieldValue, prefix: String, suffix: String = prefix): TextFieldValue {
        val text = value.text
        val start = value.selection.min.coerceIn(0, text.length)
        val end = value.selection.max.coerceIn(0, text.length)
        val selected = text.substring(start, end)
        val replacement = "$prefix$selected$suffix"
        val updated = text.replaceRange(start, end, replacement)
        val cursor = if (selected.isEmpty()) start + prefix.length else start + replacement.length
        return TextFieldValue(text = updated, selection = TextRange(cursor))
    }

    fun prefixCurrentLine(value: TextFieldValue, linePrefix: String): TextFieldValue {
        val text = value.text
        val cursor = value.selection.start.coerceIn(0, text.length)
        val lineStart = text.lastIndexOf('\n', (cursor - 1).coerceAtLeast(0)).let {
            if (it == -1) 0 else it + 1
        }
        val updated = text.substring(0, lineStart) + linePrefix + text.substring(lineStart)
        return TextFieldValue(
            text = updated,
            selection = TextRange((cursor + linePrefix.length).coerceAtMost(updated.length))
        )
    }

    fun insertAtCursor(value: TextFieldValue, snippet: String): TextFieldValue {
        val text = value.text
        val start = value.selection.min.coerceIn(0, text.length)
        val end = value.selection.max.coerceIn(0, text.length)
        val updated = text.replaceRange(start, end, snippet)
        return TextFieldValue(
            text = updated,
            selection = TextRange(start + snippet.length)
        )
    }

    /**
     * Parses headings (# / ##), quotes (>), bullets (• / -), **bold**, *italic*, ==highlight==, and `code`
     * into a clean Material 3 AnnotatedString for live Reading Preview.
     */
    fun renderRichText(
        raw: String,
        headingColor: Color,
        highlightBg: Color,
        codeBg: Color,
        quoteColor: Color
    ): AnnotatedString {
        if (raw.isBlank()) return AnnotatedString("")
        return buildAnnotatedString {
            val lines = raw.split("\n")
            lines.forEachIndexed { idx, line ->
                when {
                    line.startsWith("# ") -> {
                        pushStyle(SpanStyle(fontSize = 21.sp, fontWeight = FontWeight.Bold, color = headingColor))
                        appendInlineFormatted(line.removePrefix("# "), highlightBg, codeBg)
                        pop()
                    }
                    line.startsWith("## ") -> {
                        pushStyle(SpanStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = headingColor))
                        appendInlineFormatted(line.removePrefix("## "), highlightBg, codeBg)
                        pop()
                    }
                    line.startsWith("> ") -> {
                        pushStyle(SpanStyle(fontStyle = FontStyle.Italic, color = quoteColor))
                        append("│ ")
                        appendInlineFormatted(line.removePrefix("> "), highlightBg, codeBg)
                        pop()
                    }
                    line.startsWith("- ") -> {
                        append("• ")
                        appendInlineFormatted(line.removePrefix("- "), highlightBg, codeBg)
                    }
                    else -> {
                        appendInlineFormatted(line, highlightBg, codeBg)
                    }
                }
                if (idx < lines.lastIndex) append("\n")
            }
        }
    }

    private fun AnnotatedString.Builder.appendInlineFormatted(
        line: String,
        highlightBg: Color,
        codeBg: Color
    ) {
        val tokenRegex = Regex("(\\*\\*(.+?)\\*\\*|==(.+?)==|`(.+?)`|\\*(.+?)\\*)")
        var lastIndex = 0
        tokenRegex.findAll(line).forEach { match ->
            if (match.range.first > lastIndex) {
                append(line.substring(lastIndex, match.range.first))
            }
            val token = match.value
            when {
                token.startsWith("**") && token.endsWith("**") -> {
                    pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                    append(token.removeSurrounding("**"))
                    pop()
                }
                token.startsWith("==") && token.endsWith("==") -> {
                    pushStyle(SpanStyle(background = highlightBg, fontWeight = FontWeight.Medium))
                    append(token.removeSurrounding("=="))
                    pop()
                }
                token.startsWith("`") && token.endsWith("`") -> {
                    pushStyle(SpanStyle(background = codeBg, fontFamily = FontFamily.Monospace))
                    append(" ${token.removeSurrounding("`")} ")
                    pop()
                }
                token.startsWith("*") && token.endsWith("*") -> {
                    pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                    append(token.removeSurrounding("*"))
                    pop()
                }
                else -> append(token)
            }
            lastIndex = match.range.last + 1
        }
        if (lastIndex < line.length) {
            append(line.substring(lastIndex))
        }
    }
}
