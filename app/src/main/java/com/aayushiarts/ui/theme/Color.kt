package com.aayushiarts.ui.theme

import androidx.compose.ui.graphics.Color

// Same names as the colours in the Figma file, which still has the older teal values.
/** Orange that is dark enough for white text on it, and for small text on white. */
val Ink = Color(0xFFBF4800)
/** Brightest orange that white text can still be read on. For buttons and other filled areas. */
val Fill = Color(0xFFCC4E00)
/** The logo orange. Too light for small text. */
val Brand = Color(0xFFE85D0C)
val Paper = Color(0xFFFFFAF6)
val Surface = Color(0xFFFFFFFF)
val Mist = Color(0xFFFFF2E8)
val Line = Color(0xFFEBDDD3)
val TextDark = Color(0xFF2A1A12)
val Muted = Color(0xFF6B5549)
val Marigold = Color(0xFFFFB14A)
val Crimson = Color(0xFF8E1F3B)
val NightBlue = Color(0xFF23367F)
val Rose = Color(0xFFFBE1E4)
val Amber = Color(0xFFFFE8C9)
val Sky = Color(0xFFE1E8FB)
val Lilac = Color(0xFFECE3FA)
val Leaf = Color(0xFFDFF1E3)
val ErrorRed = Color(0xFFB00020)
/** For everything that went well. */
val SuccessGreen = Color(0xFF0E7A41)
val WhatsAppGreen = SuccessGreen
val Disabled = Color(0xFFE3D7CE)

/** The white in the glass. Less than this, and text over a dark picture is hard to read (see GlassContrastTest). */
val GlassTint = Color(0xFFFFFFFF).copy(alpha = 0.68f)
/** [Muted] for text and icons on glass, where the background can be darker. */
val MutedOnGlass = Color(0xFF4A372D)
