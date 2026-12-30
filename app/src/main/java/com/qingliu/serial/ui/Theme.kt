package com.qingliu.serial.ui

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

data class Palette(
    val dark: Boolean,
    val bg: Color,
    val card: Color,
    val cardAlt: Color,
    val surface3: Color,
    val text: Color,
    val sub: Color,
    val faint: Color,
    val border: Color,
    val line2: Color,
    val primary: Color,
    val primarySoft: Color,
    val teal: Color,
    val tealSoft: Color,
    val green: Color,
    val greenSoft: Color,
    val danger: Color,
    val dangerSoft: Color,
    val amber: Color,
    val amberSoft: Color,
    val violet: Color,
    val violetSoft: Color,
    val onPrimary: Color,
    val terminalBg: Color
)

val LightPalette = Palette(
    dark = false,
    bg = Color(0xFFF3F5F8),
    card = Color(0xFFFFFFFF),
    cardAlt = Color(0xFFF6F8FA),
    surface3 = Color(0xFFEDF1F5),
    text = Color(0xFF0E1726),
    sub = Color(0xFF516071),
    faint = Color(0xFF8390A0),
    border = Color(0xFFE4E9EF),
    line2 = Color(0xFFEEF2F5),
    primary = Color(0xFF0B6BFF),
    primarySoft = Color(0xFFE8F1FF),
    teal = Color(0xFF0A9486),
    tealSoft = Color(0xFFE1F5F1),
    green = Color(0xFF0E9A52),
    greenSoft = Color(0xFFE4F6EB),
    danger = Color(0xFFDC3D43),
    dangerSoft = Color(0xFFFFEAEB),
    amber = Color(0xFFD47A06),
    amberSoft = Color(0xFFFFF1D9),
    violet = Color(0xFF6A55D8),
    violetSoft = Color(0xFFEFECFF),
    onPrimary = Color(0xFFFFFFFF),
    terminalBg = Color(0xFFF7F9FC)
)

val DarkPalette = Palette(
    dark = true,
    bg = Color(0xFF0F1115),
    card = Color(0xFF191C22),
    cardAlt = Color(0xFF1F232B),
    surface3 = Color(0xFF262B34),
    text = Color(0xFFF0F2F5),
    sub = Color(0xFFA2AAB8),
    faint = Color(0xFF6E7787),
    border = Color(0xFF2A2F39),
    line2 = Color(0xFF232832),
    primary = Color(0xFF5A9BFF),
    primarySoft = Color(0xFF1B2A44),
    teal = Color(0xFF3EC8B8),
    tealSoft = Color(0xFF14322F),
    green = Color(0xFF3CCB7F),
    greenSoft = Color(0xFF14301F),
    danger = Color(0xFFFF6B6F),
    dangerSoft = Color(0xFF3A1E20),
    amber = Color(0xFFF0B14A),
    amberSoft = Color(0xFF3A2C15),
    violet = Color(0xFF9B90FF),
    violetSoft = Color(0xFF28244A),
    onPrimary = Color(0xFFFFFFFF),
    terminalBg = Color(0xFF12151A)
)

val LocalPalette = staticCompositionLocalOf { LightPalette }
