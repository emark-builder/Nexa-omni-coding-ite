package com.example.services

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import com.example.data.model.ProgrammingLanguage
import com.example.ui.theme.SyntaxColors

class SyntaxHighlightVisualTransformation(
    private val language: ProgrammingLanguage?,
    private val colors: SyntaxColors
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val highlighted = SyntaxHighlighter.highlight(text.text, language, colors)
        return TransformedText(highlighted, OffsetMapping.Identity)
    }
}

object SyntaxHighlighter {

    private val jsKeywords = setOf(
        "async", "await", "break", "case", "catch", "class", "const", "continue", "debugger",
        "default", "delete", "do", "else", "export", "extends", "false", "finally", "for",
        "function", "if", "import", "in", "instanceof", "let", "new", "null", "of", "return",
        "static", "super", "switch", "this", "throw", "true", "try", "typeof", "undefined",
        "var", "void", "while", "with", "yield", "from", "as"
    )

    private val pythonKeywords = setOf(
        "False", "None", "True", "and", "as", "assert", "async", "await", "break", "class",
        "continue", "def", "del", "elif", "else", "except", "finally", "for", "from", "global",
        "if", "import", "in", "is", "lambda", "nonlocal", "not", "or", "pass", "raise", "return",
        "try", "while", "with", "yield", "match", "case", "print", "self"
    )

    private val javaKeywords = setOf(
        "abstract", "assert", "boolean", "break", "byte", "case", "catch", "char", "class",
        "const", "continue", "default", "do", "double", "else", "enum", "extends", "false",
        "final", "finally", "float", "for", "if", "implements", "import", "instanceof", "int",
        "interface", "long", "native", "new", "null", "package", "private", "protected", "public",
        "return", "short", "static", "strictfp", "super", "switch", "synchronized", "this", "throw",
        "throws", "transient", "true", "try", "void", "volatile", "while", "var"
    )

    private val cppKeywords = setOf(
        "alignas", "alignof", "auto", "bool", "break", "case", "catch", "char", "class", "const",
        "constexpr", "continue", "default", "delete", "do", "double", "else", "enum", "explicit",
        "extern", "false", "float", "for", "friend", "goto", "if", "inline", "int", "long",
        "mutable", "namespace", "new", "noexcept", "nullptr", "operator", "private", "protected",
        "public", "register", "return", "short", "signed", "sizeof", "static", "struct", "switch",
        "template", "this", "throw", "true", "try", "typedef", "typename", "union", "unsigned",
        "using", "virtual", "void", "volatile", "while", "include", "define", "std", "cout", "cin"
    )

    private val phpKeywords = setOf(
        "abstract", "and", "array", "as", "break", "callable", "case", "catch", "class", "clone",
        "const", "continue", "declare", "default", "die", "do", "echo", "else", "elseif", "empty",
        "endfor", "endforeach", "endif", "endswitch", "endwhile", "eval", "exit", "extends",
        "false", "final", "finally", "fn", "for", "foreach", "function", "global", "goto", "if",
        "implements", "include", "include_once", "instanceof", "interface", "isset", "list",
        "match", "namespace", "new", "null", "or", "print", "private", "protected", "public",
        "readonly", "require", "require_once", "return", "static", "switch", "throw", "trait",
        "true", "try", "unset", "use", "var", "while", "xor", "yield"
    )

    private val csharpKeywords = setOf(
        "abstract", "as", "async", "await", "base", "bool", "break", "byte", "case", "catch",
        "char", "checked", "class", "const", "continue", "decimal", "default", "delegate", "do",
        "double", "else", "enum", "event", "explicit", "extern", "false", "finally", "fixed",
        "float", "for", "foreach", "goto", "if", "implicit", "in", "int", "interface", "internal",
        "is", "lock", "long", "namespace", "new", "null", "object", "operator", "out", "override",
        "params", "private", "protected", "public", "readonly", "record", "ref", "return", "sbyte",
        "sealed", "short", "sizeof", "static", "string", "struct", "switch", "this", "throw",
        "true", "try", "typeof", "uint", "ulong", "unchecked", "unsafe", "ushort", "using", "var",
        "virtual", "void", "volatile", "while"
    )

    private val cssAtRules = setOf(
        "media", "keyframes", "import", "font-face", "supports", "layer", "charset", "namespace",
        "important"
    )

    fun highlight(source: String, language: ProgrammingLanguage?, colors: SyntaxColors): AnnotatedString {
        if (source.isEmpty()) return AnnotatedString("")
        val builder = AnnotatedString.Builder(source)
        builder.addStyle(SpanStyle(color = colors.plain), 0, source.length)

        // Cap extreme huge files to maintain 60fps typing on mobile
        if (source.length > 60_000) return builder.toAnnotatedString()

        when (language) {
            ProgrammingLanguage.HTML -> highlightHtml(source, builder, colors)
            ProgrammingLanguage.CSS -> highlightCss(source, builder, colors)
            ProgrammingLanguage.PYTHON -> highlightCode(source, builder, colors, pythonKeywords, hashComments = true, slashComments = false, dollarVars = false)
            ProgrammingLanguage.PHP -> highlightCode(source, builder, colors, phpKeywords, hashComments = true, slashComments = true, dollarVars = true)
            ProgrammingLanguage.JAVASCRIPT -> highlightCode(source, builder, colors, jsKeywords, hashComments = false, slashComments = true, dollarVars = false)
            ProgrammingLanguage.JAVA -> highlightCode(source, builder, colors, javaKeywords, hashComments = false, slashComments = true, dollarVars = false)
            ProgrammingLanguage.CPP -> highlightCode(source, builder, colors, cppKeywords, hashComments = true, slashComments = true, dollarVars = false)
            ProgrammingLanguage.CSHARP -> highlightCode(source, builder, colors, csharpKeywords, hashComments = false, slashComments = true, dollarVars = false)
            null -> Unit
        }
        return builder.toAnnotatedString()
    }

    private fun highlightHtml(source: String, builder: AnnotatedString.Builder, colors: SyntaxColors) {
        val commentRegex = Regex("<!--[\\s\\S]*?-->")
        val tagRegex = Regex("</?([a-zA-Z][a-zA-Z0-9-]*)")
        val attrRegex = Regex("\\s([a-zA-Z_:][-a-zA-Z0-9_:.]*)(?=\\s*=)")
        val stringRegex = Regex("\"[^\"]*\"|'[^']*'")

        tagRegex.findAll(source).forEach { m ->
            builder.addStyle(SpanStyle(color = colors.typeOrTag), m.range.first, m.range.last + 1)
        }
        attrRegex.findAll(source).forEach { m ->
            val g = m.groups[1] ?: return@forEach
            builder.addStyle(SpanStyle(color = colors.attributeOrProp), g.range.first, g.range.last + 1)
        }
        stringRegex.findAll(source).forEach { m ->
            builder.addStyle(SpanStyle(color = colors.string), m.range.first, m.range.last + 1)
        }
        commentRegex.findAll(source).forEach { m ->
            builder.addStyle(SpanStyle(color = colors.comment), m.range.first, m.range.last + 1)
        }
    }

    private fun highlightCss(source: String, builder: AnnotatedString.Builder, colors: SyntaxColors) {
        val propRegex = Regex("([a-zA-Z-]+)(?=\\s*:)")
        val selectorRegex = Regex("([.#][a-zA-Z_-][a-zA-Z0-9_-]*)")
        val atRuleRegex = Regex("@([a-zA-Z-]+)")
        val numberRegex = Regex("\\b\\d+(\\.\\d+)?(px|em|rem|%|vh|vw|s|ms|deg|fr)?\\b")
        val hexRegex = Regex("#[0-9a-fA-F]{3,8}\\b")
        val stringRegex = Regex("\"[^\"]*\"|'[^']*'")
        val commentRegex = Regex("/\\*[\\s\\S]*?\\*/")

        selectorRegex.findAll(source).forEach { m ->
            builder.addStyle(SpanStyle(color = colors.typeOrTag), m.range.first, m.range.last + 1)
        }
        propRegex.findAll(source).forEach { m ->
            builder.addStyle(SpanStyle(color = colors.attributeOrProp), m.range.first, m.range.last + 1)
        }
        atRuleRegex.findAll(source).forEach { m ->
            val rule = m.groups[1]?.value.orEmpty()
            if (rule in cssAtRules || rule.isNotEmpty()) {
                builder.addStyle(SpanStyle(color = colors.keyword), m.range.first, m.range.last + 1)
            }
        }
        numberRegex.findAll(source).forEach { m ->
            builder.addStyle(SpanStyle(color = colors.number), m.range.first, m.range.last + 1)
        }
        hexRegex.findAll(source).forEach { m ->
            builder.addStyle(SpanStyle(color = colors.number), m.range.first, m.range.last + 1)
        }
        stringRegex.findAll(source).forEach { m ->
            builder.addStyle(SpanStyle(color = colors.string), m.range.first, m.range.last + 1)
        }
        commentRegex.findAll(source).forEach { m ->
            builder.addStyle(SpanStyle(color = colors.comment), m.range.first, m.range.last + 1)
        }
    }

    private fun highlightCode(
        source: String,
        builder: AnnotatedString.Builder,
        colors: SyntaxColors,
        keywords: Set<String>,
        hashComments: Boolean,
        slashComments: Boolean,
        dollarVars: Boolean
    ) {
        val numberRegex = Regex("\\b\\d+(\\.\\d+)?([eE][+-]?\\d+)?[fFdDlLuU]?\\b")
        val wordRegex = Regex("\\b[a-zA-Z_][a-zA-Z0-9_]*\\b")
        val varRegex = if (dollarVars) Regex("\\$[a-zA-Z_][a-zA-Z0-9_]*") else null
        val stringRegex = Regex("\"(?:\\\\.|[^\"\\\\])*\"|'(?:\\\\.|[^'\\\\])*'|`(?:\\\\.|[^`\\\\])*`")
        val blockCommentRegex = if (slashComments) Regex("/\\*[\\s\\S]*?\\*/") else null
        val lineCommentRegex = when {
            slashComments && hashComments -> Regex("(//[^\\n]*|#[^\\n]*)")
            slashComments -> Regex("//[^\\n]*")
            hashComments -> Regex("#[^\\n]*")
            else -> null
        }

        wordRegex.findAll(source).forEach { m ->
            val word = m.value
            when {
                word in keywords -> builder.addStyle(SpanStyle(color = colors.keyword), m.range.first, m.range.last + 1)
                word.first().isUpperCase() && word.length > 1 -> builder.addStyle(SpanStyle(color = colors.typeOrTag), m.range.first, m.range.last + 1)
            }
        }
        varRegex?.findAll(source)?.forEach { m ->
            builder.addStyle(SpanStyle(color = colors.attributeOrProp), m.range.first, m.range.last + 1)
        }
        numberRegex.findAll(source).forEach { m ->
            builder.addStyle(SpanStyle(color = colors.number), m.range.first, m.range.last + 1)
        }
        stringRegex.findAll(source).forEach { m ->
            builder.addStyle(SpanStyle(color = colors.string), m.range.first, m.range.last + 1)
        }
        blockCommentRegex?.findAll(source)?.forEach { m ->
            builder.addStyle(SpanStyle(color = colors.comment), m.range.first, m.range.last + 1)
        }
        lineCommentRegex?.findAll(source)?.forEach { m ->
            builder.addStyle(SpanStyle(color = colors.comment), m.range.first, m.range.last + 1)
        }
    }
}
