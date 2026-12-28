package com.aayushiarts.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.aayushiarts.R

private val AnekLatin = FontFamily(
    Font(R.font.anek_latin_regular, FontWeight.Normal),
    Font(R.font.anek_latin_medium, FontWeight.Medium),
    Font(R.font.anek_latin_semibold, FontWeight.SemiBold),
    Font(R.font.anek_latin_bold, FontWeight.Bold),
)

private fun style(weight: FontWeight, size: Int, line: Int) =
    TextStyle(fontFamily = AnekLatin, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp)

/** Same names as the text styles in the Figma file. */
object AppType {
    val display = style(FontWeight.Bold, 32, 36)
    val title = style(FontWeight.Bold, 24, 28)
    val heading = style(FontWeight.SemiBold, 19, 24)
    val body = style(FontWeight.Normal, 16, 24)
    val bodyStrong = style(FontWeight.SemiBold, 16, 24)
    val small = style(FontWeight.Normal, 14, 20)
    val smallStrong = style(FontWeight.SemiBold, 14, 20)
    val caption = style(FontWeight.Medium, 12, 16)
}

val Typography = Typography(
    titleLarge = AppType.title,
    titleMedium = AppType.heading,
    bodyLarge = AppType.body,
    bodyMedium = AppType.small,
    bodySmall = AppType.small,
    labelLarge = AppType.bodyStrong,
)
