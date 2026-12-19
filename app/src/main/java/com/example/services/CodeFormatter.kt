package com.example.services

import com.example.data.model.ProgrammingLanguage

object CodeFormatter {

    fun format(source: String, language: ProgrammingLanguage?, tabSize: Int = 2): String {
        if (source.isBlank()) return source
        val indentUnit = " ".repeat(tabSize.coerceIn(2, 8))
        return when (language) {
            ProgrammingLanguage.HTML -> formatHtml(source, indentUnit)
            ProgrammingLanguage.PYTHON -> formatPython(source)
            ProgrammingLanguage.CSS,
            ProgrammingLanguage.JAVASCRIPT,
            ProgrammingLanguage.JAVA,
            ProgrammingLanguage.CPP,
            ProgrammingLanguage.PHP,
            ProgrammingLanguage.CSHARP -> formatBraceLanguage(source, indentUnit)
            null -> source.lines().joinToString("\n") { it.trimEnd() }
        }
    }

    private fun formatBraceLanguage(source: String, indentUnit: String): String {
        var indent = 0
        val out = StringBuilder()
        val lines = source.replace("\r\n", "\n").lines()
        lines.forEachIndexed { index, raw ->
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) {
                if (index < lines.lastIndex) out.append('\n')
                return@forEachIndexed
            }
            val startsWithClosing = trimmed.startsWith("}") || trimmed.startsWith("]") || trimmed.startsWith(")")
            if (startsWithClosing) {
                indent = (indent - 1).coerceAtLeast(0)
            }
            out.append(indentUnit.repeat(indent)).append(trimmed)
            if (index < lines.lastIndex) out.append('\n')

            val netDelta = countNetBraceDelta(trimmed)
            indent = if (startsWithClosing) {
                (indent + netDelta + 1).coerceAtLeast(0)
            } else {
                (indent + netDelta).coerceAtLeast(0)
            }
        }
        return out.toString()
    }

    private fun countNetBraceDelta(line: String): Int {
        var delta = 0
        var inSingle = false
        var inDouble = false
        var escaped = false
        for (i in line.indices) {
            val ch = line[i]
            if (escaped) {
                escaped = false
                continue
            }
            if (ch == '\\') {
                escaped = true
                continue
            }
            if (!inSingle && ch == '"') {
                inDouble = !inDouble
                continue
            }
            if (!inDouble && ch == '\'') {
                inSingle = !inSingle
                continue
            }
            if (inSingle || inDouble) continue
            if (ch == '/' && i + 1 < line.length && line[i + 1] == '/') break
            when (ch) {
                '{', '[' -> delta++
                '}', ']' -> delta--
            }
        }
        return delta
    }

    private fun formatHtml(source: String, indentUnit: String): String {
        val voidTags = setOf(
            "area", "base", "br", "col", "embed", "hr", "img", "input", "link",
            "meta", "param", "source", "track", "wbr", "!doctype"
        )
        var indent = 0
        val out = StringBuilder()
        val lines = source.replace("\r\n", "\n").lines()
        lines.forEachIndexed { index, raw ->
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) {
                if (index < lines.lastIndex) out.append('\n')
                return@forEachIndexed
            }
            if (trimmed.startsWith("</")) {
                indent = (indent - 1).coerceAtLeast(0)
            }
            out.append(indentUnit.repeat(indent)).append(trimmed)
            if (index < lines.lastIndex) out.append('\n')

            val openMatch = Regex("^<([!a-zA-Z][a-zA-Z0-9-]*)").find(trimmed)
            if (openMatch != null) {
                val tagName = openMatch.groupValues[1].lowercase()
                val selfClosing = trimmed.endsWith("/>") || tagName in voidTags
                val closesSameLine = trimmed.contains("</$tagName>")
                if (!selfClosing && !closesSameLine && !trimmed.startsWith("<!--")) {
                    indent++
                }
            }
        }
        return out.toString()
    }

    private fun formatPython(source: String): String =
        source.replace("\r\n", "\n")
            .lines()
            .joinToString("\n") { it.replace("\t", "    ").trimEnd() }

    /**
     * Computes leading indentation for a newly inserted newline.
     */
    fun computeNextLineIndent(textBeforeCursor: String, language: ProgrammingLanguage?, tabSize: Int): String {
        val currentLine = textBeforeCursor.substringAfterLast('\n')
        val leadingSpaces = currentLine.takeWhile { it == ' ' || it == '\t' }
        val trimmed = currentLine.trimEnd()
        val unit = " ".repeat(tabSize.coerceIn(2, 8))
        val shouldIndentMore = when (language) {
            ProgrammingLanguage.PYTHON -> trimmed.endsWith(":")
            ProgrammingLanguage.HTML -> {
                trimmed.endsWith(">") && !trimmed.endsWith("/>") && !trimmed.startsWith("</") && !trimmed.contains("</")
            }
            else -> trimmed.endsWith("{") || trimmed.endsWith("(") || trimmed.endsWith("[")
        }
        return if (shouldIndentMore) "$leadingSpaces$unit" else leadingSpaces
    }
}
