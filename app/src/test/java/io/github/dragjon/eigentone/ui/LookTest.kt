package io.github.dragjon.eigentone.ui

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.luminance
import io.github.dragjon.eigentone.ui.SeedScheme.Look
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LookTest {
    // A Galaxy A54's own colours, read from the phone.
    private val galaxyDark = darkColorScheme(
        primary = Color(0xFF387AFF), onPrimary = Color(0xFFFCFCFF), surface = Color(0xFF17171A), onSurface = Color(0xFFFCFCFF),
        onSurfaceVariant = Color(0xFFFCFCFF), outline = Color(0xFFA3A3A7), outlineVariant = Color(0xFF44464F),
        surfaceContainerLowest = Color(0xFF010102), surfaceContainerLow = Color(0xFF252528),
        surfaceContainerHigh = Color(0xFF4D4D52), surfaceContainerHighest = Color(0xFF23262E),
    )
    private val galaxyLight = lightColorScheme(
        primary = Color(0xFF387AFF), onPrimary = Color(0xFFFCFCFF), surface = Color(0xFFFCFCFF), onSurface = Color(0xFF010102),
        onSurfaceVariant = Color(0xFF010102), outline = Color(0xFF848487), outlineVariant = Color(0xFFC5C6D0),
        surfaceContainerLowest = Color(0xFFFCFCFF), surfaceContainerLow = Color(0xFFF1F1F3),
        surfaceContainerHigh = Color(0xFFCCCCCE), surfaceContainerHighest = Color(0xFFE1E2ED),
    )

    private fun apart(a: Color, b: Color): Double {
        val x = a.convert(ColorSpaces.CieLab)
        val y = b.convert(ColorSpaces.CieLab)
        return Math.sqrt(((x.red - y.red).toDouble().let { it * it } + (x.green - y.green).toDouble().let { it * it } + (x.blue - y.blue).toDouble().let { it * it }))
    }

    private fun roles(t: ThemeColors) = mapOf(
        "page" to t.background, "bar" to t.bar, "panel" to t.surface, "raised" to t.surfaceHigh, "menu" to t.tooltip, "line" to t.line,
        "outline" to t.outline, "text" to t.text, "dim" to t.textDim, "lit" to t.lit, "on lit" to t.onLit, "accent" to t.accent,
    )

    @Test fun theSlidersCanReachAGalaxysOwnColours() {
        val look = SeedScheme.lookOf(galaxyLight, galaxyDark)
        assertEquals(true, look.vivid)
        // As the sliders would make it from the numbers someone reads out: whole degrees and per cent.
        val p = SeedScheme.picked(look.seed!!, vivid = true)
        val typed = Look(
            SeedScheme.fromPicked(p.hue.toInt().toFloat(), Math.round(p.saturation * 100) / 100f, Math.round(p.lightness * 100) / 100f, vivid = true),
            vivid = true, tint = Math.round(look.tint * 100) / 100f,
        )
        println("LOOK $p tint ${look.tint}")
        for ((dark, phone) in listOf(true to galaxyDark, false to galaxyLight)) {
            val want = roles(themeColors(phone, dark, false))
            val got = roles(themeColors(SeedScheme.scheme(typed, dark), dark, false))
            for ((name, colour) in want) {
                val off = apart(colour, got.getValue(name))
                println("LOOK dark=$dark $name ${"%.1f".format(off)}")
                assertTrue("$name dark=$dark is $off away", off < 3.0)
            }
        }
    }

    @Test fun aVividColourCanBeReadWhateverIsPicked() {
        for (hue in 0 until 360 step 15) for (s in listOf(0f, 0.5f, 1f)) for (l in listOf(0f, 0.5f, 1f)) for (dark in listOf(true, false)) for (tint in listOf(0f, 1f, 3f)) {
            val c = SeedScheme.scheme(Look(SeedScheme.fromPicked(hue.toFloat(), s, l, true), true, tint), dark)
            fun contrast(a: Color, b: Color) = (maxOf(a.luminance(), b.luminance()) + 0.05) / (minOf(a.luminance(), b.luminance()) + 0.05)
            val what = "hue $hue s $s l $l dark $dark tint $tint"
            // As the Galaxy's own white on blue, which is 3.9.
            assertTrue(what, contrast(c.onPrimary, c.primary) >= 3.4)
            assertTrue(what, contrast(c.primary, c.surface) >= 3.4)
            assertTrue(what, contrast(c.onSurface, c.surface) >= 7.0)
        }
    }

    @Test fun coloursSavedBeforeLookTheSame() {
        for (seed in SeedScheme.SWATCHES + SeedScheme.fromPicked(200f, 0.6f, 0.3f)) for (dark in listOf(true, false)) {
            assertEquals(themeColors(SeedScheme.scheme(seed, dark), dark, false), themeColors(SeedScheme.scheme(Look(seed), dark), dark, false))
        }
    }
}
