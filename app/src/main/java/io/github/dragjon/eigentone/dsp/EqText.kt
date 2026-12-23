package io.github.dragjon.eigentone.dsp

/** Evens out EQ text from web pages, other apps and Windows editors, so what looks right to a person reads right. */
object EqText {
    /** Pages and apps, this one included, write minus as a sign or a dash rather than a hyphen. */
    private val minus = Regex("[\u2212\u2013\uFE63\uFF0D]")
    private val space = Regex("[\u00A0\u2007\u2009\u202F]")

    /** Without the mark some editors put first, which hid the first line. */
    fun plain(text: String): String = text.removePrefix("\uFEFF").replace(minus, "-").replace(space, " ")

    /** A file's text, also when saved as "Unicode" in Windows, which is UTF-16 with a mark first to say so. */
    fun decode(bytes: ByteArray): String = when {
        bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte() -> String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
        bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte() -> String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
        else -> bytes.decodeToString().removePrefix("\uFEFF")
    }
}
