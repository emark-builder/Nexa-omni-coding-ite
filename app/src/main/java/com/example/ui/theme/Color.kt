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

// Dark Studio Surfaces
val DarkBg = Color(0xFF090D16)
val DarkSurface = Color(0xFF0F1623)
val DarkSurfaceVariant = Color(0xFF161F30)
val DarkSurfaceHigh = Color(0xFF1E293B)
val DarkOutline = Color(0xFF273449)
val DarkOutlineSubtle = Color(0xFF1C2638)
val DarkTextPrimary = Color(0xFFF1F5F9)
val DarkTextSecondary = Color(0xFF94A3B8)

// Light Studio Surfaces
val LightBg = Color(0xFFF8FAFC)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFF1F5F9)
val LightSurfaceHigh = Color(0xFFE2E8F0)
val LightOutline = Color(0xFFCBD5E1)
val LightOutlineSubtle = Color(0xFFE2E8F0)
val LightTextPrimary = Color(0xFF0F172A)
val LightTextSecondary = Color(0xFF475569)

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
