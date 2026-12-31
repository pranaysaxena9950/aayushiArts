package com.aayushiarts

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.aayushiarts.ui.ButtonKind
import com.aayushiarts.ui.theme.Disabled
import com.aayushiarts.ui.theme.GlassTint
import com.aayushiarts.ui.theme.Ink
import com.aayushiarts.ui.theme.Mist
import com.aayushiarts.ui.theme.Muted
import com.aayushiarts.ui.theme.MutedOnGlass
import com.aayushiarts.ui.theme.TextDark
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** WCAG AA asks for a contrast of at least 4.5 to 1 for text. */
class GlassContrastTest {
    private fun contrast(a: Color, b: Color): Float {
        val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
        return (light + 0.05f) / (dark + 0.05f)
    }

    private fun check(name: String, text: Color, background: Color) {
        val ratio = contrast(text, background)
        println("$name: %.2f".format(ratio))
        assertTrue("$name is $ratio", ratio >= 4.5f)
    }

    /** Nothing behind the glass can be darker than black, so this covers every picture. The highlights only make it lighter. */
    @Test
    fun textOnGlassIsReadableOverBlack() {
        val darkest = GlassTint.compositeOver(Color.Black)
        check("TextDark on glass", TextDark, darkest)
        check("MutedOnGlass on glass", MutedOnGlass, darkest)
    }

    @Test
    fun solidPartsOnGlassAreReadable() {
        for (kind in ButtonKind.entries) {
            assertEquals("$kind must be solid", 1f, kind.background.alpha)
            check("$kind button", kind.content, kind.background)
        }
        check("Disabled button", Muted, Disabled)
        check("Open tab", Ink, Mist)
    }
}
