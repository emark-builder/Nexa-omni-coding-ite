package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Brand & Accent Tokens
val NexaCyan = Color(0xFF22D3EE)
val NexaCyanDark = Color(0xFF0891B2)
val NexaIndigo = Color(0xFF6366F1)
val NexaIndigoDeep = Color(0xFF4F46E5)
val NexaEmerald = Color(0xFF10B981)
val NexaAmber = Color(0xFFF59E0B)
val NexaRose = Color(0xFFF43F5E)

// Dark Studio Surfaces — calm, high-legibility obsidian hierarchy
val DarkBg = Color(0xFF070B13)
val DarkSurface = Color(0xFF0C121E)
val DarkSurfaceVariant = Color(0xFF121A2A)
val DarkSurfaceHigh = Color(0xFF1A2438)
val DarkOutline = Color(0xFF2D3C54)
val DarkOutlineSubtle = Color(0xFF1E293B)
val DarkTextPrimary = Color(0xFFF3F6FA)
val DarkTextSecondary = Color(0xFF9AA9BF)

// Light Studio Surfaces — crisp porcelain depth with high contrast
val LightBg = Color(0xFFF5F7FA)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFEEF2F6)
val LightSurfaceHigh = Color(0xFFE2E8F0)
val LightOutline = Color(0xFFB8C4D4)
val LightOutlineSubtle = Color(0xFFDCE3EC)
val LightTextPrimary = Color(0xFF0C1424)
val LightTextSecondary = Color(0xFF455469)

// Language Brand Colors
val LangHtml = Color(0xFFF97316)
val LangCss = Color(0xFF38BDF8)
val LangJs = Color(0xFFEAB308)
val LangPython = Color(0xFF3B82F6)
val LangJava = Color(0xFFEF4444)
val LangCpp = Color(0xFF818CF8)
val LangPhp = Color(0xFFA78BFA)
val LangCSharp = Color(0xFF34D399)

// Syntax Highlighting Palettes
data class SyntaxColors(
    val keyword: Color,
    val string: Color,
    val comment: Color,
    val number: Color,
    val typeOrTag: Color,
    val attributeOrProp: Color,
    val operator: Color,
    val plain: Color,
    val gutter: Color,
    val editorBg: Color
)

val DarkSyntaxColors = SyntaxColors(
    keyword = Color(0xFF818CF8),
    string = Color(0xFF34D399),
    comment = Color(0xFF64748B),
    number = Color(0xFFFBBF24),
    typeOrTag = Color(0xFF22D3EE),
    attributeOrProp = Color(0xFFF472B6),
    operator = Color(0xFFCBD5E1),
    plain = Color(0xFFE2E8F0),
    gutter = Color(0xFF475569),
    editorBg = Color(0xFF0B111E)
)

val LightSyntaxColors = SyntaxColors(
    keyword = Color(0xFF4F46E5),
    string = Color(0xFF047857),
    comment = Color(0xFF94A3B8),
    number = Color(0xFFB45309),
    typeOrTag = Color(0xFF0284C7),
    attributeOrProp = Color(0xFFBE185D),
    operator = Color(0xFF475569),
    plain = Color(0xFF0F172A),
    gutter = Color(0xFF94A3B8),
    editorBg = Color(0xFFFFFFFF)
)
