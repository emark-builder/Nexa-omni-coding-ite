package com.example.data.model

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.LangCSharp
import com.example.ui.theme.LangCpp
import com.example.ui.theme.LangCss
import com.example.ui.theme.LangHtml
import com.example.ui.theme.LangJava
import com.example.ui.theme.LangJs
import com.example.ui.theme.LangPhp
import com.example.ui.theme.LangPython

enum class ProgrammingLanguage(
    val id: String,
    val displayName: String,
    val shortCode: String,
    val defaultExtension: String,
    val extensions: List<String>,
    val color: Color,
    val runsInLocalBrowser: Boolean,
    val runtimeApiName: String?,
    val runtimeNote: String
) {
    HTML(
        id = "html",
        displayName = "HTML",
        shortCode = "HTML",
        defaultExtension = "html",
        extensions = listOf("html", "htm"),
        color = LangHtml,
        runsInLocalBrowser = true,
        runtimeApiName = null,
        runtimeNote = "Runs directly offline in the built-in sandboxed preview."
    ),
    CSS(
        id = "css",
        displayName = "CSS",
        shortCode = "CSS",
        defaultExtension = "css",
        extensions = listOf("css"),
        color = LangCss,
        runsInLocalBrowser = true,
        runtimeApiName = null,
        runtimeNote = "Runs directly offline inside HTML live preview."
    ),
    JAVASCRIPT(
        id = "javascript",
        displayName = "JavaScript",
        shortCode = "JS",
        defaultExtension = "js",
        extensions = listOf("js", "mjs", "cjs"),
        color = LangJs,
        runsInLocalBrowser = true,
        runtimeApiName = "javascript",
        runtimeNote = "Runs directly offline in WebView preview, or online via remote runtime."
    ),
    PYTHON(
        id = "python",
        displayName = "Python",
        shortCode = "PY",
        defaultExtension = "py",
        extensions = listOf("py"),
        color = LangPython,
        runsInLocalBrowser = false,
        runtimeApiName = "python",
        runtimeNote = "Requires an online execution runtime (configured in Settings)."
    ),
    JAVA(
        id = "java",
        displayName = "Java",
        shortCode = "JAVA",
        defaultExtension = "java",
        extensions = listOf("java"),
        color = LangJava,
        runsInLocalBrowser = false,
        runtimeApiName = "java",
        runtimeNote = "Requires an online JVM execution runtime (configured in Settings)."
    ),
    CPP(
        id = "cpp",
        displayName = "C++",
        shortCode = "C++",
        defaultExtension = "cpp",
        extensions = listOf("cpp", "cc", "cxx", "hpp", "h"),
        color = LangCpp,
        runsInLocalBrowser = false,
        runtimeApiName = "c++",
        runtimeNote = "Requires an online C++ compiler runtime (configured in Settings)."
    ),
    PHP(
        id = "php",
        displayName = "PHP",
        shortCode = "PHP",
        defaultExtension = "php",
        extensions = listOf("php"),
        color = LangPhp,
        runsInLocalBrowser = false,
        runtimeApiName = "php",
        runtimeNote = "Requires an online PHP runtime (configured in Settings)."
    ),
    CSHARP(
        id = "csharp",
        displayName = "C#",
        shortCode = "C#",
        defaultExtension = "cs",
        extensions = listOf("cs"),
        color = LangCSharp,
        runsInLocalBrowser = false,
        runtimeApiName = "csharp",
        runtimeNote = "Requires an online .NET/Mono runtime (configured in Settings)."
    );

    companion object {
        const val MAX_LANGUAGES_PER_PROJECT = 3

        fun fromId(id: String): ProgrammingLanguage? =
            entries.firstOrNull { it.id.equals(id.trim(), ignoreCase = true) }

        fun fromFileName(fileName: String): ProgrammingLanguage? {
            val ext = fileName.substringAfterLast('.', "").lowercase()
            if (ext.isEmpty()) return null
            return entries.firstOrNull { ext in it.extensions }
        }

        fun encodeList(languages: List<ProgrammingLanguage>): String =
            languages.distinct().take(MAX_LANGUAGES_PER_PROJECT).joinToString(",") { it.id }

        fun decodeList(encoded: String): List<ProgrammingLanguage> {
            if (encoded.isBlank()) return emptyList()
            return encoded.split(",")
                .mapNotNull { fromId(it) }
                .distinct()
                .take(MAX_LANGUAGES_PER_PROJECT)
        }
    }
}
