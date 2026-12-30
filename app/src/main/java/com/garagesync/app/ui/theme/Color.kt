package com.garagesync.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

val Navy = Color(0xFF16274A)
val Amber = Color(0xFFFFB627)
val Periwinkle = Color(0xFF8FA6DA)

@Immutable
data class Palette(
    val background: Color,
    val card: Color,
    val ink: Color,
    val muted: Color,
    val line: Color,
    val field: Color,
    val outline: Color,
    val hero: Color,
    val heroTrack: Color,
    val heroMuted: Color,
    /** Selected chips and the main save button. */
    val strong: Color,
    val onStrong: Color,
    val segment: Color,
    val chip: Color,
    val barMuted: Color,
    val amberSoft: Color,
    val onAmberSoft: Color,
    val slate: Color,
    val good: Color,
    val onGood: Color,
    val goodBar: Color,
    val warn: Color,
    val onWarn: Color,
    val danger: Color,
)

val LightPalette = Palette(
    background = Color(0xFFF4F6F9),
    card = Color.White,
    ink = Navy,
    muted = Color(0xFF596377),
    line = Color(0xFFE4E7ED),
    field = Color(0xFFF1F3F7),
    outline = Color(0xFFBCC4D2),
    hero = Navy,
    heroTrack = Color(0xFF34456B),
    heroMuted = Color(0xFFC3CBDC),
    strong = Navy,
    onStrong = Color.White,
    segment = Color.White,
    chip = Color(0xFFE8ECF4),
    barMuted = Color(0xFFC6CDDB),
    amberSoft = Color(0xFFFFE4AF),
    onAmberSoft = Navy,
    slate = Color(0xFF8D98AB),
    good = Color(0xFFE4F3E9),
    onGood = Color(0xFF17573A),
    goodBar = Color(0xFF8CCBA5),
    warn = Color(0xFFFDE6E6),
    onWarn = Color(0xFF98191B),
    danger = Color(0xFF98191B),
)

val DarkPalette = Palette(
    background = Color(0xFF0C1424),
    card = Color(0xFF172238),
    ink = Color(0xFFEDF1F9),
    muted = Color(0xFFA3AEC4),
    line = Color(0xFF2A3753),
    field = Color(0xFF22304C),
    outline = Color(0xFF4A5876),
    hero = Color(0xFF1F3563),
    heroTrack = Color(0xFF3C5286),
    heroMuted = Color(0xFFC3CBDC),
    strong = Color(0xFFDCE4F5),
    onStrong = Navy,
    segment = Color(0xFF3A4A6C),
    chip = Color(0xFF2A3753),
    barMuted = Color(0xFF445473),
    amberSoft = Color(0xFF6B5324),
    onAmberSoft = Color(0xFFFFE4AF),
    slate = Color(0xFF75829B),
    good = Color(0xFF173A2A),
    onGood = Color(0xFFB4E3C6),
    goodBar = Color(0xFF4E9A6E),
    warn = Color(0xFF4A1F24),
    onWarn = Color(0xFFFFC4C4),
    danger = Color(0xFFFF9A9A),
)
