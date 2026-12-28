package com.chesscoach.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.chesscoach.app.ui.theme.CoachColors

private val SENTENCE_SPACE_REGEX = Regex("(?<=[a-z)][.?!;])(?=[A-Z])|(?<=[a-h][1-8][.?!])(?=[A-Z])")
private val MULTI_SPACE_REGEX = Regex("[ \\t]{2,}")
private val HTML_TAG_REGEX = Regex("(?i)<(/?)(br|p|div|ul|ol|li|h[1-6]|hr|b|strong|i|em|code|table|tr|td)(\\s[^>]*)?>")

/**
 * Ensures clean spaces after sentence punctuation and strips collapsed newlines/whitespace
 * without disturbing decimals (+0.64), chess move numbers (3... Nf6, 1. e4), or abbreviations.
 */
fun normalizeSentenceSpacing(text: String): String {
    if (text.isEmpty()) return text
    return text
        .replace(SENTENCE_SPACE_REGEX, " ")
        .replace(MULTI_SPACE_REGEX, " ")
        .trim()
}

private fun decodeHtmlEntities(s: String): String = s
    .replace("&amp;", "&")
    .replace("&lt;", "<")
    .replace("&gt;", ">")
    .replace("&quot;", "\"")
    .replace("&#39;", "'")
    .replace("&apos;", "'")
    .replace("&nbsp;", " ")
    .replace("&mdash;", "\u2014")
    .replace("&ndash;", "\u2013")
    .replace("&rarr;", "\u2192")
    .replace("&larr;", "\u2190")
    .replace("&times;", "\u00D7")

/**
 * Lightweight HTML-to-AnnotatedString renderer for C++17 lesson prose and Ask answers.
 * Preserves paragraph/list boundaries cleanly and fixes glued headings/sentences.
 */
@Composable
fun simpleHtmlToAnnotated(html: String): AnnotatedString {
    val textPrimary = CoachColors.TextPrimary
    val textSecondary = CoachColors.TextSecondary

    return remember(html, textPrimary, textSecondary) {
        val sb = StringBuilder(html.length + 32)
        val listStack = ArrayDeque<Pair<Boolean, Int>>() // (isOrdered, counter)
        var lastIdx = 0

        fun ensureNewline(count: Int = 1) {
            if (sb.isEmpty()) return
            var trailing = 0
            var k = sb.length - 1
            while (k >= 0 && sb[k] == '\n') {
                trailing++
                k--
            }
            while (trailing < count) {
                sb.append('\n')
                trailing++
            }
        }

        for (m in HTML_TAG_REGEX.findAll(html)) {
            if (m.range.first > lastIdx) {
                sb.append(html, lastIdx, m.range.first)
            }
            val closing = m.groupValues[1] == "/"
            val tag = m.groupValues[2].lowercase()
            when {
                tag == "br" -> sb.append('\n')
                tag == "hr" -> ensureNewline(2)
                tag == "p" || tag == "div" || tag.startsWith("h") -> ensureNewline(2)
                tag == "ul" && !closing -> {
                    ensureNewline(1)
                    listStack.addLast(false to 0)
                }
                tag == "ol" && !closing -> {
                    ensureNewline(1)
                    listStack.addLast(true to 0)
                }
                (tag == "ul" || tag == "ol") && closing -> {
                    if (listStack.isNotEmpty()) listStack.removeLast()
                    ensureNewline(2)
                }
                tag == "li" && !closing -> {
                    ensureNewline(1)
                    val top = listStack.lastOrNull()
                    if (top != null && top.first) {
                        val next = top.second + 1
                        listStack[listStack.lastIndex] = true to next
                        sb.append("$next. ")
                    } else {
                        sb.append("\u2022 ")
                    }
                }
                tag == "li" && closing -> ensureNewline(1)
                tag == "tr" -> ensureNewline(1)
                tag == "td" && closing -> sb.append("  ")
                tag == "b" || tag == "strong" || tag == "i" || tag == "em" -> {
                    // Keep inline formatting tags so the second pass styles them accurately.
                    sb.append(if (closing) "</$tag>" else "<$tag>")
                }
            }
            lastIdx = m.range.last + 1
        }
        if (lastIdx < html.length) {
            sb.append(html, lastIdx, html.length)
        }

        val cleaned = decodeHtmlEntities(sb.toString())
            .replace(SENTENCE_SPACE_REGEX, " ")
            .replace(Regex("[ \\t]+\\n"), "\n")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()

        buildAnnotatedString {
            var i = 0
            var boldDepth = 0
            var italicDepth = 0
            while (i < cleaned.length) {
                if (cleaned[i] == '<') {
                    val close = cleaned.indexOf('>', i)
                    if (close > i) {
                        val tag = cleaned.substring(i + 1, close).trim().lowercase()
                        when {
                            tag == "b" || tag == "strong" -> boldDepth++
                            tag == "/b" || tag == "/strong" -> boldDepth = (boldDepth - 1).coerceAtLeast(0)
                            tag == "i" || tag == "em" -> italicDepth++
                            tag == "/i" || tag == "/em" -> italicDepth = (italicDepth - 1).coerceAtLeast(0)
                        }
                        i = close + 1
                        continue
                    }
                }
                val nextTag = cleaned.indexOf('<', i).let { if (it < 0) cleaned.length else it }
                val segment = cleaned.substring(i, nextTag)
                if (segment.isNotEmpty()) {
                    val start = length
                    append(segment)
                    if (boldDepth > 0 || italicDepth > 0) {
                        addStyle(
                            SpanStyle(
                                fontWeight = if (boldDepth > 0) FontWeight.SemiBold else FontWeight.Normal,
                                fontStyle = if (italicDepth > 0) FontStyle.Italic else FontStyle.Normal,
                                color = if (boldDepth > 0) textPrimary else textSecondary,
                            ),
                            start,
                            length
                        )
                    }
                }
                i = nextTag
            }
        }
    }
}
