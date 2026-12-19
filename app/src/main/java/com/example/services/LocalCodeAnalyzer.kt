package com.example.services

import com.example.data.model.DiagnosticIssue
import com.example.data.model.IssueSeverity
import com.example.data.model.ProgrammingLanguage

/**
 * Genuine offline static analyzer inspecting user code locally without internet.
 */
object LocalCodeAnalyzer {

    fun analyze(source: String, language: ProgrammingLanguage?, fileName: String): List<DiagnosticIssue> {
        if (source.isBlank()) {
            return listOf(
                DiagnosticIssue(
                    line = 1,
                    severity = IssueSeverity.INFO,
                    title = "Empty file",
                    explanation = "'$fileName' has no source code yet.",
                    suggestion = "Start writing code to run syntax and quality checks."
                )
            )
        }

        val issues = mutableListOf<DiagnosticIssue>()
        val lines = source.replace("\r\n", "\n").lines()

        // 1. Delimiter balance check for brace/code languages
        if (language != ProgrammingLanguage.HTML) {
            checkBalancedDelimiters(source, issues)
        } else {
            checkHtmlTags(source, issues)
        }

        // 2. Line-by-line language-specific diagnostics
        lines.forEachIndexed { idx, raw ->
            val lineNo = idx + 1
            val trimmed = raw.trim()

            if (trimmed.contains("TODO") || trimmed.contains("FIXME")) {
                issues.add(
                    DiagnosticIssue(
                        line = lineNo,
                        severity = IssueSeverity.INFO,
                        title = "Pending task comment",
                        explanation = "Found a TODO/FIXME note on line $lineNo.",
                        suggestion = "Complete or clean up pending notes before production builds."
                    )
                )
            }

            when (language) {
                ProgrammingLanguage.JAVASCRIPT -> {
                    if (Regex("\\beval\\s*\\(").containsMatchIn(trimmed)) {
                        issues.add(
                            DiagnosticIssue(
                                line = lineNo,
                                severity = IssueSeverity.WARNING,
                                title = "Avoid eval()",
                                explanation = "eval() executes arbitrary strings and creates security and performance risks.",
                                suggestion = "Use JSON.parse(), safe lookup objects, or explicit functions instead."
                            )
                        )
                    }
                    if (Regex("\\bvar\\s+[a-zA-Z_]").containsMatchIn(trimmed)) {
                        issues.add(
                            DiagnosticIssue(
                                line = lineNo,
                                severity = IssueSeverity.INFO,
                                title = "Legacy 'var' declaration",
                                explanation = "'var' is function-scoped and can cause unexpected hoisting bugs.",
                                suggestion = "Prefer 'const' or 'let' for predictable block scoping."
                            )
                        )
                    }
                    if (Regex("[^=!<>]==[^=]").containsMatchIn(trimmed)) {
                        issues.add(
                            DiagnosticIssue(
                                line = lineNo,
                                severity = IssueSeverity.WARNING,
                                title = "Loose equality (==)",
                                explanation = "Loose equality performs implicit type coercion.",
                                suggestion = "Use strict equality (===) and inequality (!==)."
                            )
                        )
                    }
                }
                ProgrammingLanguage.PYTHON -> {
                    if (raw.startsWith("\t") && lines.any { it.startsWith("    ") }) {
                        issues.add(
                            DiagnosticIssue(
                                line = lineNo,
                                severity = IssueSeverity.ERROR,
                                title = "Mixed tabs and spaces",
                                explanation = "Python raises TabError when tabs and spaces are mixed in indentation.",
                                suggestion = "Run Format to normalize indentation to 4 spaces."
                            )
                        )
                    }
                    if (Regex("^(if|elif|else|for|while|def|class|try|except|finally|with)\\b.*").matches(trimmed) &&
                        !trimmed.endsWith(":") && !trimmed.contains("#")
                    ) {
                        issues.add(
                            DiagnosticIssue(
                                line = lineNo,
                                severity = IssueSeverity.ERROR,
                                title = "Missing colon ':'",
                                explanation = "Python block statements must end with a colon ':'.",
                                suggestion = "Add ':' at the end of line $lineNo."
                            )
                        )
                    }
                    if (Regex("^except\\s*:").containsMatchIn(trimmed)) {
                        issues.add(
                            DiagnosticIssue(
                                line = lineNo,
                                severity = IssueSeverity.WARNING,
                                title = "Bare except clause",
                                explanation = "Catching all exceptions hides programming errors and interrupts.",
                                suggestion = "Catch specific exceptions such as 'except ValueError as e:'."
                            )
                        )
                    }
                }
                ProgrammingLanguage.PHP -> {
                    if (lineNo == 1 && !source.trimStart().startsWith("<?php")) {
                        issues.add(
                            DiagnosticIssue(
                                line = 1,
                                severity = IssueSeverity.WARNING,
                                title = "Missing <?php opening tag",
                                explanation = "PHP scripts must begin with '<?php' to execute on a PHP runtime.",
                                suggestion = "Add '<?php' at the top of the file."
                            )
                        )
                    }
                }
                ProgrammingLanguage.JAVA -> {
                    if (Regex("catch\\s*\\([^)]*\\)\\s*\\{\\s*\\}").containsMatchIn(trimmed)) {
                        issues.add(
                            DiagnosticIssue(
                                line = lineNo,
                                severity = IssueSeverity.WARNING,
                                title = "Empty catch block",
                                explanation = "Swallowing exceptions silently makes debugging failures very difficult.",
                                suggestion = "Log or handle the exception explicitly."
                            )
                        )
                    }
                }
                ProgrammingLanguage.CPP -> {
                    if (trimmed.contains("gets(")) {
                        issues.add(
                            DiagnosticIssue(
                                line = lineNo,
                                severity = IssueSeverity.ERROR,
                                title = "Unsafe gets() call",
                                explanation = "gets() has no bounds checking and causes buffer overflows.",
                                suggestion = "Use std::getline(std::cin, str) or fgets()."
                            )
                        )
                    }
                }
                ProgrammingLanguage.CSHARP -> {
                    if (Regex("catch\\s*\\{?\\s*\\}").containsMatchIn(trimmed)) {
                        issues.add(
                            DiagnosticIssue(
                                line = lineNo,
                                severity = IssueSeverity.WARNING,
                                title = "Empty catch block",
                                explanation = "Silent exception swallowing can hide runtime crashes.",
                                suggestion = "Log or rethrow the caught exception."
                            )
                        )
                    }
                }
                ProgrammingLanguage.CSS -> {
                    if (trimmed.contains("!important")) {
                        issues.add(
                            DiagnosticIssue(
                                line = lineNo,
                                severity = IssueSeverity.INFO,
                                title = "Use of !important",
                                explanation = "Excessive !important flags make CSS specificity harder to maintain.",
                                suggestion = "Consider refining selector specificity instead."
                            )
                        )
                    }
                }
                ProgrammingLanguage.HTML -> {
                    if (trimmed.contains("<img", ignoreCase = true) && !trimmed.contains("alt=", ignoreCase = true)) {
                        issues.add(
                            DiagnosticIssue(
                                line = lineNo,
                                severity = IssueSeverity.WARNING,
                                title = "Image missing alt attribute",
                                explanation = "Images without alt text hurt accessibility and screen readers.",
                                suggestion = "Add an alt=\"...\" description to the <img> tag."
                            )
                        )
                    }
                }
                null -> Unit
            }
        }

        return issues.distinctBy { "${it.line}:${it.title}" }.sortedBy { it.line }
    }

    private fun checkBalancedDelimiters(source: String, issues: MutableList<DiagnosticIssue>) {
        val stack = ArrayDeque<Pair<Char, Int>>()
        var line = 1
        var inSingle = false
        var inDouble = false
        var inLineComment = false
        var inBlockComment = false
        var i = 0
        while (i < source.length) {
            val ch = source[i]
            val next = if (i + 1 < source.length) source[i + 1] else '\u0000'
            if (ch == '\n') {
                line++
                inLineComment = false
                i++
                continue
            }
            if (inLineComment) {
                i++
                continue
            }
            if (inBlockComment) {
                if (ch == '*' && next == '/') {
                    inBlockComment = false
                    i += 2
                    continue
                }
                i++
                continue
            }
            if (!inSingle && !inDouble) {
                if (ch == '/' && next == '/') {
                    inLineComment = true
                    i += 2
                    continue
                }
                if (ch == '/' && next == '*') {
                    inBlockComment = true
                    i += 2
                    continue
                }
            }
            if (ch == '\\' && (inSingle || inDouble)) {
                i += 2
                continue
            }
            if (ch == '"' && !inSingle) {
                inDouble = !inDouble
                i++
                continue
            }
            if (ch == '\'' && !inDouble) {
                inSingle = !inSingle
                i++
                continue
            }
            if (inSingle || inDouble) {
                i++
                continue
            }
            when (ch) {
                '(', '{', '[' -> stack.addLast(ch to line)
                ')', '}', ']' -> {
                    val expected = when (ch) {
                        ')' -> '('
                        '}' -> '{'
                        else -> '['
                    }
                    if (stack.isEmpty()) {
                        issues.add(
                            DiagnosticIssue(
                                line = line,
                                severity = IssueSeverity.ERROR,
                                title = "Unmatched closing '$ch'",
                                explanation = "Found '$ch' on line $line without a matching opening '$expected'.",
                                suggestion = "Remove the extra '$ch' or add the opening '$expected'."
                            )
                        )
                    } else {
                        val (open, openLine) = stack.removeLast()
                        if (open != expected) {
                            issues.add(
                                DiagnosticIssue(
                                    line = line,
                                    severity = IssueSeverity.ERROR,
                                    title = "Mismatched delimiter '$ch'",
                                    explanation = "Line $line closes '$ch' but the most recent open delimiter is '$open' on line $openLine.",
                                    suggestion = "Match '$open' and '$ch' pairs properly."
                                )
                            )
                        }
                    }
                }
            }
            i++
        }
        if (inSingle || inDouble) {
            issues.add(
                DiagnosticIssue(
                    line = line,
                    severity = IssueSeverity.ERROR,
                    title = "Unterminated string literal",
                    explanation = "A string quote opened earlier was not closed before the end of the file.",
                    suggestion = "Close the open quote before finishing the statement."
                )
            )
        }
        while (stack.isNotEmpty()) {
            val (open, openLine) = stack.removeLast()
            val close = when (open) {
                '(' -> ')'
                '{' -> '}'
                else -> ']'
            }
            issues.add(
                DiagnosticIssue(
                    line = openLine,
                    severity = IssueSeverity.ERROR,
                    title = "Unclosed '$open'",
                    explanation = "'$open' opened on line $openLine is missing its closing '$close'.",
                    suggestion = "Add '$close' where this block should end."
                )
            )
        }
    }

    private fun checkHtmlTags(source: String, issues: MutableList<DiagnosticIssue>) {
        val voidTags = setOf(
            "area", "base", "br", "col", "embed", "hr", "img", "input", "link",
            "meta", "param", "source", "track", "wbr"
        )
        val cleaned = source.replace(Regex("<!--[\\s\\S]*?-->")) { m ->
            m.value.replace(Regex("[^\\n]"), " ")
        }
        val tagRegex = Regex("<(/?)([a-zA-Z][a-zA-Z0-9-]*)[^>]*?(/?)>")
        val stack = ArrayDeque<Pair<String, Int>>()
        tagRegex.findAll(cleaned).forEach { match ->
            val isClosing = match.groupValues[1] == "/"
            val tag = match.groupValues[2].lowercase()
            val isSelfClosing = match.groupValues[3] == "/" || tag in voidTags
            val line = cleaned.substring(0, match.range.first).count { it == '\n' } + 1
            if (isSelfClosing) return@forEach
            if (!isClosing) {
                stack.addLast(tag to line)
            } else {
                val matchIdx = stack.indexOfLast { it.first == tag }
                if (matchIdx == -1) {
                    issues.add(
                        DiagnosticIssue(
                            line = line,
                            severity = IssueSeverity.ERROR,
                            title = "Unexpected </$tag>",
                            explanation = "Closing tag </$tag> on line $line has no matching opening <$tag>.",
                            suggestion = "Remove </$tag> or add its opening <$tag> tag."
                        )
                    )
                } else {
                    while (stack.size > matchIdx + 1) {
                        val (unclosed, openLine) = stack.removeLast()
                        issues.add(
                            DiagnosticIssue(
                                line = openLine,
                                severity = IssueSeverity.ERROR,
                                title = "Unclosed <$unclosed>",
                                explanation = "<$unclosed> opened on line $openLine was not closed before </$tag>.",
                                suggestion = "Close </$unclosed> before </$tag>."
                            )
                        )
                    }
                    stack.removeLast()
                }
            }
        }
        while (stack.isNotEmpty()) {
            val (unclosed, openLine) = stack.removeLast()
            issues.add(
                DiagnosticIssue(
                    line = openLine,
                    severity = IssueSeverity.ERROR,
                    title = "Unclosed <$unclosed>",
                    explanation = "<$unclosed> opened on line $openLine reaches end of file without </$unclosed>.",
                    suggestion = "Add </$unclosed>."
                )
            )
        }
    }
}
