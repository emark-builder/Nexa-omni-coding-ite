package com.example.services

import com.example.data.model.DiagnosticIssue
import com.example.data.model.IssueSeverity
import com.example.data.model.ProgrammingLanguage

data class LanguageCandidate(
    val language: ProgrammingLanguage,
    val score: Int,
    val confidencePercent: Int,
    val matchedSignals: List<String>
)

data class CodeSymbol(
    val kind: String, // "fn", "class", "tag", "selector", "method", "ns", "struct"
    val name: String,
    val line: Int
)

data class CodeSensorReport(
    val effectiveLanguage: ProgrammingLanguage?,
    val detectedCandidate: LanguageCandidate?,
    val runnerUps: List<LanguageCandidate>,
    val isAutoDetected: Boolean,
    val totalLines: Int,
    val codeLines: Int,
    val commentLines: Int,
    val blankLines: Int,
    val charCount: Int,
    val wordCount: Int,
    val estimatedTokens: Int,
    val branchComplexity: Int,
    val healthScore: Int,
    val bracketBalanceOk: Boolean,
    val errorCount: Int,
    val warningCount: Int,
    val infoCount: Int,
    val symbols: List<CodeSymbol>,
    val diagnostics: List<DiagnosticIssue>
) {
    companion object {
        val EMPTY = CodeSensorReport(
            effectiveLanguage = null,
            detectedCandidate = null,
            runnerUps = emptyList(),
            isAutoDetected = false,
            totalLines = 1,
            codeLines = 0,
            commentLines = 0,
            blankLines = 1,
            charCount = 0,
            wordCount = 0,
            estimatedTokens = 0,
            branchComplexity = 0,
            healthScore = 100,
            bracketBalanceOk = true,
            errorCount = 0,
            warningCount = 0,
            infoCount = 0,
            symbols = emptyList(),
            diagnostics = emptyList()
        )
    }
}

/**
 * Real-time offline Coding Sensor engine:
 * - Multi-signal weighted language auto-detection across all 8 supported languages
 * - Live line/word/token/complexity/health metrics
 * - Symbol outline extraction (functions, classes, methods, HTML landmarks, CSS selectors)
 * - Live syntax & delimiter diagnostics via LocalCodeAnalyzer
 */
object CodingSensorEngine {

    private data class SignalRule(val label: String, val pattern: Regex, val weight: Int)

    private val languageRules: Map<ProgrammingLanguage, List<SignalRule>> = mapOf(
        ProgrammingLanguage.HTML to listOf(
            SignalRule("<!DOCTYPE html>", Regex("<!DOCTYPE\\s+html", RegexOption.IGNORE_CASE), 45),
            SignalRule("<html>/<head>/<body>", Regex("<(html|head|body|main|section|header|footer|nav|article)\\b", RegexOption.IGNORE_CASE), 28),
            SignalRule("HTML tags", Regex("<(div|span|p|a|h[1-6]|ul|ol|li|button|input|form|img|script|style|table|canvas)\\b[^>]*>", RegexOption.IGNORE_CASE), 18),
            SignalRule("Closing tag </...>", Regex("</[a-zA-Z][a-zA-Z0-9-]*>"), 16),
            SignalRule("HTML attribute", Regex("\\b(class|id|href|src|alt|type|placeholder|charset)="), 10)
        ),
        ProgrammingLanguage.CSS to listOf(
            SignalRule("@media/@keyframes/@import", Regex("@(media|keyframes|import|font-face|supports|layer)\\b"), 32),
            SignalRule("CSS property declarations", Regex("\\b(display|position|background|background-color|color|margin|padding|border|font-size|font-family|flex-direction|justify-content|align-items|grid-template-columns|box-shadow|border-radius|transition|animation|width|height)\\s*:"), 16),
            SignalRule("CSS units", Regex(":\\s*[^;\\n]*(px|rem|em|vh|vw|%|fr)\\b"), 14),
            SignalRule("Selector block", Regex("^[.#]?[a-zA-Z*][a-zA-Z0-9_\\-\\s,>+~.#:\\[\\]='\"*]*\\{\\s*$", RegexOption.MULTILINE), 22),
            SignalRule(":root / CSS var", Regex("(:root\\s*\\{|var\\(--[a-zA-Z0-9-]+\\))"), 26)
        ),
        ProgrammingLanguage.JAVASCRIPT to listOf(
            SignalRule("console.log/error", Regex("\\bconsole\\.(log|error|warn|info|table)\\s*\\("), 28),
            SignalRule("const/let declaration", Regex("\\b(const|let)\\s+[a-zA-Z_$][a-zA-Z0-9_$]*\\s*="), 18),
            SignalRule("Arrow function =>", Regex("=>\\s*[\\{(a-zA-Z0-9\"'`]"), 22),
            SignalRule("function keyword", Regex("\\bfunction\\s+[a-zA-Z_$]?[a-zA-Z0-9_$]*\\s*\\("), 22),
            SignalRule("DOM API", Regex("\\b(document|window)\\.(getElementById|querySelector|addEventListener|createElement)"), 30),
            SignalRule("JS async/await/export", Regex("\\b(async\\s+function|export\\s+(default|const|function)|import\\s+.*\\s+from\\s+['\"]|===|!==)"), 18),
            SignalRule("JSON/Promise/fetch", Regex("\\b(fetch\\s*\\(|Promise\\.|JSON\\.(parse|stringify)|module\\.exports|require\\s*\\()"), 22)
        ),
        ProgrammingLanguage.PYTHON to listOf(
            SignalRule("def function():", Regex("^\\s*(async\\s+)?def\\s+[a-zA-Z_][a-zA-Z0-9_]*\\s*\\([^)]*\\)\\s*(->[^:]+)?:\\s*$", RegexOption.MULTILINE), 34),
            SignalRule("if __name__ == '__main__'", Regex("if\\s+__name__\\s*==\\s*['\"]__main__['\"]"), 45),
            SignalRule("print()", Regex("\\bprint\\s*\\("), 18),
            SignalRule("elif / except / pass", Regex("^\\s*(elif\\b.*:|except\\b.*:|finally:|else:|pass\\s*$)", RegexOption.MULTILINE), 20),
            SignalRule("import / from ... import", Regex("^\\s*(from\\s+[a-zA-Z0-9_.]+\\s+import\\s+|import\\s+[a-zA-Z0-9_.]+\\s*$)", RegexOption.MULTILINE), 22),
            SignalRule("class Name:", Regex("^\\s*class\\s+[a-zA-Z_][a-zA-Z0-9_]*(\\([^)]*\\))?:\\s*$", RegexOption.MULTILINE), 26),
            SignalRule("self. / f-string", Regex("(\\bself\\.[a-zA-Z_]|\\bf[\"'][^\"']*\\{)"), 18)
        ),
        ProgrammingLanguage.JAVA to listOf(
            SignalRule("public static void main", Regex("public\\s+static\\s+void\\s+main\\s*\\(\\s*String"), 48),
            SignalRule("System.out.print", Regex("\\bSystem\\.(out|err)\\.(println|print|printf)\\s*\\("), 38),
            SignalRule("Java package/import", Regex("^\\s*(package\\s+[a-z0-9_.]+;|import\\s+java\\.[a-zA-Z0-9_.*]+;)", RegexOption.MULTILINE), 34),
            SignalRule("public/private class", Regex("\\b(public|private|protected)?\\s*class\\s+[A-Z][a-zA-Z0-9_]*\\s*(extends|implements|\\{)"), 20),
            SignalRule("Java annotations", Regex("@(Override|Deprecated|SuppressWarnings|Nullable|NonNull)\\b"), 22),
            SignalRule("Java types/new", Regex("\\b(ArrayList|HashMap|List|Map|Set|String\\[\\]|final\\s+int|boolean\\s+[a-z])"), 16)
        ),
        ProgrammingLanguage.CPP to listOf(
            SignalRule("#include <...>", Regex("^\\s*#include\\s*[<\"][a-zA-Z0-9_./]+[\">]", RegexOption.MULTILINE), 42),
            SignalRule("std:: / cout / cin", Regex("\\b(std::|cout\\s*<<|cin\\s*>>|endl\\b)"), 38),
            SignalRule("using namespace std", Regex("using\\s+namespace\\s+std\\s*;"), 40),
            SignalRule("int main()", Regex("\\bint\\s+main\\s*\\([^)]*\\)\\s*\\{"), 30),
            SignalRule("C++ templates/pointers", Regex("\\b(vector|string|map|unique_ptr|shared_ptr)\\s*<|nullptr\\b|->"), 18),
            SignalRule("C++ class/struct", Regex("\\b(public:|private:|protected:|struct\\s+[A-Z][a-zA-Z0-9_]*)"), 18)
        ),
        ProgrammingLanguage.PHP to listOf(
            SignalRule("<?php tag", Regex("<\\?php\\b", RegexOption.IGNORE_CASE), 60),
            SignalRule("echo / print_r / var_dump", Regex("\\b(echo|print_r|var_dump|die|isset|empty)\\b"), 24),
            SignalRule("PHP \$variables", Regex("\\\$[a-zA-Z_][a-zA-Z0-9_]*\\s*(=|->|;|,|\\))"), 26),
            SignalRule("PHP superglobals", Regex("\\\$_(GET|POST|SESSION|COOKIE|SERVER|REQUEST|FILES)\\b"), 40),
            SignalRule("PHP arrow -> / =>", Regex("(\\\$this->|array\\s*\\(|function\\s+[a-zA-Z_]+\\([^)]*\\\$)"), 24)
        ),
        ProgrammingLanguage.CSHARP to listOf(
            SignalRule("using System;", Regex("^\\s*using\\s+System(\\.[A-Za-z0-9_.]+)?;\\s*$", RegexOption.MULTILINE), 44),
            SignalRule("Console.WriteLine", Regex("\\bConsole\\.(WriteLine|Write|ReadLine)\\s*\\("), 38),
            SignalRule("C# namespace block", Regex("^\\s*namespace\\s+[A-Z][a-zA-Z0-9_.]*", RegexOption.MULTILINE), 28),
            SignalRule("static void Main", Regex("\\b(static\\s+)?(async\\s+Task|void)\\s+Main\\s*\\("), 34),
            SignalRule("C# properties/LINQ", Regex("\\{\\s*get;\\s*(private\\s+)?set;\\s*\\}|\\b(IEnumerable|Task<|List<|Dictionary<|record\\s+[A-Z]|string\\s+[a-z])"), 22)
        )
    )

    fun detectLanguages(source: String): List<LanguageCandidate> {
        if (source.isBlank()) return emptyList()
        val sample = if (source.length > 25_000) source.substring(0, 25_000) else source

        val rawScores = languageRules.mapNotNull { (lang, rules) ->
            var score = 0
            val matched = mutableListOf<String>()
            rules.forEach { rule ->
                val hits = rule.pattern.findAll(sample).count()
                if (hits > 0) {
                    val bonus = ((hits - 1).coerceAtMost(3)) * (rule.weight / 4)
                    score += rule.weight + bonus
                    matched.add(rule.label)
                }
            }
            if (score > 0) Triple(lang, score, matched) else null
        }.sortedByDescending { it.second }

        if (rawScores.isEmpty()) return emptyList()
        val topScore = rawScores.first().second
        val secondScore = rawScores.getOrNull(1)?.second ?: 0

        return rawScores.take(4).mapIndexed { index, (lang, score, matched) ->
            val confidence = if (index == 0) {
                val base = (score.toFloat() / 65f).coerceIn(0f, 0.85f)
                val separation = ((score - secondScore).toFloat() / (score.coerceAtLeast(1)).toFloat()) * 0.25f
                ((base + separation) * 100f).toInt().coerceIn(28, 99)
            } else {
                ((score.toFloat() / topScore.coerceAtLeast(1).toFloat()) * 78f).toInt().coerceIn(5, 80)
            }
            LanguageCandidate(
                language = lang,
                score = score,
                confidencePercent = confidence,
                matchedSignals = matched.take(4)
            )
        }
    }

    fun analyze(
        source: String,
        manualLanguage: ProgrammingLanguage?,
        fileName: String,
        autoDetectEnabled: Boolean
    ): CodeSensorReport {
        if (source.isEmpty()) {
            return CodeSensorReport.EMPTY.copy(
                effectiveLanguage = manualLanguage ?: ProgrammingLanguage.fromFileName(fileName)
            )
        }

        val candidates = detectLanguages(source)
        val topCandidate = candidates.firstOrNull()
        val fileLang = ProgrammingLanguage.fromFileName(fileName)

        val isAutoDetected = manualLanguage == null && (autoDetectEnabled || fileLang == null) && topCandidate != null
        val effectiveLang = when {
            manualLanguage != null -> manualLanguage
            autoDetectEnabled && topCandidate != null -> topCandidate.language
            fileLang != null -> fileLang
            else -> topCandidate?.language
        }

        val lines = source.replace("\r\n", "\n").lines()
        var blank = 0
        var comments = 0
        var code = 0
        var inBlock = false

        lines.forEach { raw ->
            val t = raw.trim()
            when {
                t.isEmpty() -> blank++
                inBlock -> {
                    comments++
                    if (t.contains("*/") || t.contains("-->")) inBlock = false
                }
                t.startsWith("//") || t.startsWith("#") && effectiveLang != ProgrammingLanguage.CSS && effectiveLang != ProgrammingLanguage.HTML -> comments++
                t.startsWith("/*") || t.startsWith("<!--") -> {
                    comments++
                    if (!t.contains("*/") && !t.contains("-->")) inBlock = true
                }
                else -> code++
            }
        }

        val words = Regex("\\S+").findAll(source).count()
        val estTokens = ((source.length / 4.0) + (lines.size * 0.25)).toInt().coerceAtLeast(1)
        val branchComplexity = Regex("\\b(if|else if|elif|for|foreach|while|switch|case|catch|try)\\b|&&|\\|\\||\\?").findAll(source).count()

        val effectiveFileName = fileName.ifBlank {
            defaultFileNameFor(effectiveLang)
        }
        val diagnostics = LocalCodeAnalyzer.analyze(source, effectiveLang, effectiveFileName)
            .filterNot { it.title == "Empty file" }

        val errorCount = diagnostics.count { it.severity == IssueSeverity.ERROR }
        val warningCount = diagnostics.count { it.severity == IssueSeverity.WARNING }
        val infoCount = diagnostics.count { it.severity == IssueSeverity.INFO }
        val bracketBalanceOk = diagnostics.none {
            it.title.startsWith("Unclosed") ||
                it.title.startsWith("Unmatched") ||
                it.title.startsWith("Mismatched") ||
                it.title.startsWith("Unexpected </") ||
                it.title.startsWith("Unterminated")
        }

        val health = (100 - (errorCount * 16) - (warningCount * 6) - (infoCount * 1)).coerceIn(0, 100)
        val symbols = extractSymbols(source, effectiveLang)

        return CodeSensorReport(
            effectiveLanguage = effectiveLang,
            detectedCandidate = topCandidate,
            runnerUps = candidates.drop(1),
            isAutoDetected = isAutoDetected,
            totalLines = lines.size,
            codeLines = code,
            commentLines = comments,
            blankLines = blank,
            charCount = source.length,
            wordCount = words,
            estimatedTokens = estTokens,
            branchComplexity = branchComplexity,
            healthScore = health,
            bracketBalanceOk = bracketBalanceOk,
            errorCount = errorCount,
            warningCount = warningCount,
            infoCount = infoCount,
            symbols = symbols.take(60),
            diagnostics = diagnostics
        )
    }

    fun defaultFileNameFor(language: ProgrammingLanguage?): String = when (language) {
        ProgrammingLanguage.HTML -> "index.html"
        ProgrammingLanguage.CSS -> "styles.css"
        ProgrammingLanguage.JAVASCRIPT -> "main.js"
        ProgrammingLanguage.PYTHON -> "main.py"
        ProgrammingLanguage.JAVA -> "Main.java"
        ProgrammingLanguage.CPP -> "main.cpp"
        ProgrammingLanguage.PHP -> "index.php"
        ProgrammingLanguage.CSHARP -> "Program.cs"
        null -> "code.txt"
    }

    private fun extractSymbols(source: String, lang: ProgrammingLanguage?): List<CodeSymbol> {
        val result = mutableListOf<CodeSymbol>()
        val lines = source.replace("\r\n", "\n").lines()

        val jsFn = Regex("\\b(?:async\\s+)?function\\s+([a-zA-Z_\$][a-zA-Z0-9_\$]*)\\s*\\(")
        val jsArrow = Regex("\\b(?:const|let|var)\\s+([a-zA-Z_\$][a-zA-Z0-9_\$]*)\\s*=\\s*(?:async\\s+)?(?:\\([^)]*\\)|[a-zA-Z_\$][a-zA-Z0-9_\$]*)\\s*=>")
        val pyDef = Regex("^\\s*(?:async\\s+)?def\\s+([a-zA-Z_][a-zA-Z0-9_]*)\\s*\\(")
        val classDecl = Regex("\\b(class|struct|interface|record|namespace)\\s+([A-Za-z_][A-Za-z0-9_.]*)")
        val cLikeMethod = Regex("^\\s*(?:public|private|protected|internal|static|virtual|override|async|final|inline|\\s)+[\\w<>\\[\\]*&]+\\s+([a-zA-Z_][a-zA-Z0-9_]*)\\s*\\([^;]*$")
        val htmlLandmark = Regex("<(header|nav|main|section|article|footer|form|canvas|table)\\b([^>]*)>", RegexOption.IGNORE_CASE)
        val idAttr = Regex("id\\s*=\\s*[\"']([^\"']+)[\"']")
        val cssSel = Regex("^\\s*([.#@][a-zA-Z0-9_\\-]+)\\s*\\{?")

        lines.forEachIndexed { idx, line ->
            val lineNo = idx + 1
            when (lang) {
                ProgrammingLanguage.HTML -> {
                    htmlLandmark.findAll(line).forEach { m ->
                        val tag = m.groupValues[1].lowercase()
                        val id = idAttr.find(m.groupValues[2])?.groupValues?.get(1)
                        result.add(CodeSymbol("tag", if (id != null) "<$tag#$id>" else "<$tag>", lineNo))
                    }
                }
                ProgrammingLanguage.CSS -> {
                    cssSel.find(line)?.let { m ->
                        result.add(CodeSymbol("selector", m.groupValues[1], lineNo))
                    }
                }
                ProgrammingLanguage.PYTHON -> {
                    pyDef.find(line)?.let { result.add(CodeSymbol("fn", it.groupValues[1], lineNo)) }
                    classDecl.find(line)?.let { result.add(CodeSymbol(it.groupValues[1], it.groupValues[2], lineNo)) }
                }
                ProgrammingLanguage.JAVASCRIPT -> {
                    jsFn.find(line)?.let { result.add(CodeSymbol("fn", it.groupValues[1], lineNo)) }
                    jsArrow.find(line)?.let { result.add(CodeSymbol("fn", it.groupValues[1], lineNo)) }
                    classDecl.find(line)?.let { result.add(CodeSymbol(it.groupValues[1], it.groupValues[2], lineNo)) }
                }
                ProgrammingLanguage.PHP -> {
                    jsFn.find(line)?.let { result.add(CodeSymbol("fn", it.groupValues[1], lineNo)) }
                    classDecl.find(line)?.let { result.add(CodeSymbol(it.groupValues[1], it.groupValues[2], lineNo)) }
                }
                else -> {
                    classDecl.find(line)?.let { result.add(CodeSymbol(it.groupValues[1], it.groupValues[2], lineNo)) }
                    cLikeMethod.find(line)?.let { m ->
                        val name = m.groupValues[1]
                        if (name !in setOf("if", "for", "while", "switch", "catch", "return")) {
                            result.add(CodeSymbol("method", name, lineNo))
                        }
                    }
                }
            }
        }
        return result.distinctBy { "${it.line}:${it.name}" }
    }
}
