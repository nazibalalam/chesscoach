package com.chesscoach.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.chesscoach.app.ui.theme.CoachColors

/**
 * Lightweight HTML-to-AnnotatedString renderer for C++17 lesson prose and Ask answers.
 * Captures reactive theme colors outside buildAnnotatedString for Compose safety.
 */
@Composable
fun simpleHtmlToAnnotated(html: String): AnnotatedString {
    val textPrimary = CoachColors.TextPrimary
    val textSecondary = CoachColors.TextSecondary

    return remember(html, textPrimary, textSecondary) {
        val cleaned = html
            .replace(Regex("(?i)<br\\s*/?>"), "\n")
            .replace(Regex("(?i)</p>"), "\n\n")
            .replace(Regex("(?i)<li[^>]*>"), "\u2022 ")
            .replace(Regex("(?i)</li>"), "\n")
            .replace(Regex("(?i)</?(ul|ol|p|div|table|tr|td|h2|h3)[^>]*>"), "")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&nbsp;", " ")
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
