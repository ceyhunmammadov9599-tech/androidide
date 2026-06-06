package com.androidide.core.editor

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight

object SyntaxHighlighter {

    // IDE color palette
    private val colorKeyword   = Color(0xFF569CD6)
    private val colorString    = Color(0xFFCE9178)
    private val colorComment   = Color(0xFF6A9955)
    private val colorNumber    = Color(0xFFB5CEA8)
    private val colorAnnotation = Color(0xFF4EC9B0)
    private val colorType      = Color(0xFF4EC9B0)

    private val kotlinKeywords = setOf(
        "fun", "val", "var", "class", "object", "interface", "data", "sealed",
        "enum", "abstract", "open", "override", "private", "public", "protected",
        "internal", "companion", "return", "if", "else", "when", "for", "while",
        "do", "in", "is", "as", "by", "import", "package", "null", "true", "false",
        "this", "super", "init", "constructor", "suspend", "coroutine", "inline",
        "reified", "crossinline", "noinline", "lateinit", "lazy", "by", "typealias",
        "throw", "try", "catch", "finally", "continue", "break"
    )

    private val javaKeywords = setOf(
        "public", "private", "protected", "static", "final", "abstract", "class",
        "interface", "extends", "implements", "return", "void", "int", "long",
        "float", "double", "boolean", "char", "byte", "short", "new", "this",
        "super", "if", "else", "for", "while", "do", "switch", "case", "default",
        "break", "continue", "import", "package", "null", "true", "false",
        "try", "catch", "finally", "throw", "throws", "instanceof", "synchronized"
    )

    private val pythonKeywords = setOf(
        "def", "class", "import", "from", "return", "if", "elif", "else", "for",
        "while", "in", "not", "and", "or", "is", "lambda", "with", "as", "pass",
        "break", "continue", "try", "except", "finally", "raise", "yield",
        "async", "await", "None", "True", "False", "global", "nonlocal", "del",
        "assert", "print"
    )

    fun highlight(code: String, extension: String): AnnotatedString {
        val keywords = when (extension) {
            "kt", "kts" -> kotlinKeywords
            "java"       -> javaKeywords
            "py"         -> pythonKeywords
            else         -> emptySet()
        }

        return buildAnnotatedString {
            append(code)
            if (keywords.isEmpty()) return@buildAnnotatedString

            // Keywords
            val wordRegex = Regex("\\b(${keywords.joinToString("|")})\\b")
            wordRegex.findAll(code).forEach { match ->
                addStyle(
                    SpanStyle(color = colorKeyword, fontWeight = FontWeight.SemiBold),
                    match.range.first, match.range.last + 1
                )
            }

            // Strings (double and single quotes)
            val stringRegex = Regex("(\"[^\"\\n]*\"|'[^'\\n]*')")
            stringRegex.findAll(code).forEach { match ->
                addStyle(SpanStyle(color = colorString), match.range.first, match.range.last + 1)
            }

            // Line comments
            val commentRegex = when (extension) {
                "py" -> Regex("#[^\\n]*")
                else -> Regex("//[^\\n]*")
            }
            commentRegex.findAll(code).forEach { match ->
                addStyle(
                    SpanStyle(color = colorComment, fontStyle = FontStyle.Italic),
                    match.range.first, match.range.last + 1
                )
            }

            // Numbers
            Regex("\\b\\d+(\\.\\d+)?\\b").findAll(code).forEach { match ->
                addStyle(SpanStyle(color = colorNumber), match.range.first, match.range.last + 1)
            }

            // Annotations / decorators
            Regex("@\\w+").findAll(code).forEach { match ->
                addStyle(SpanStyle(color = colorAnnotation), match.range.first, match.range.last + 1)
            }
        }
    }
}
