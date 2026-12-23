package io.github.dragjon.eigentone.dsp

import io.github.dragjon.eigentone.data.ShapePoint
import io.github.dragjon.eigentone.data.ShapeText
import org.junit.Assert.assertEquals
import org.junit.Test

/** EQ files as they arrive from web pages and Windows editors, not only as AutoEq writes them. */
class AutoEqTextTest {
    private val plain = "Preamp: -6.2 dB\nFilter 1: ON PK Fc 105 Hz Gain -3.5 dB Q 0.70\nFilter 2: ON HSC Fc 8000 Hz Gain 2.0 dB Q 0.71\n"

    /** A gain that couldn't be read came in as 0 dB, without a word. */
    @Test fun aMinusSignOrDashReadsAsMinus() {
        for (sign in listOf("\u2212", "\u2013")) assertEquals(AutoEqParser.parse(plain), AutoEqParser.parse(plain.replace("-", sign)))
    }

    @Test fun spacesFromAWebPageRead() =
        assertEquals(AutoEqParser.parse(plain), AutoEqParser.parse(plain.replace(" ", "\u00A0")))

    @Test fun aFileSavedAsUnicodeInWindowsReads() {
        assertEquals(plain, EqText.decode(plain.toByteArray()))
        assertEquals(plain, EqText.decode("\uFEFF$plain".toByteArray()))
        assertEquals(plain, EqText.decode("\uFEFF$plain".toByteArray(Charsets.UTF_16LE)))
        assertEquals(plain, EqText.decode("\uFEFF$plain".toByteArray(Charsets.UTF_16BE)))
        assertEquals("", EqText.decode(ByteArray(0)))
    }

    /** The mark some Windows editors put first hid the first line, which is the preamp. */
    @Test fun aByteOrderMarkDoesntHideTheFirstLine() {
        assertEquals(-6.2, AutoEqParser.parse("\uFEFF$plain")!!.preampDb, 0.0)
        assertEquals(listOf(ShapePoint(20.0, -3.0), ShapePoint(25.0, 1.5)), ShapeText.parseGraphicEq("\uFEFFGraphicEQ: 20 -3; 25 1.5"))
    }
}
