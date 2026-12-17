package io.github.dragjon.eigentone.data

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Blocks in a section are laid out by SettingBlock and VisualBlock in Controls.kt, never padded by hand, so their
 * spacing can't drift apart again (tester feedback, more than once). This fails on a hand-padded one.
 */
class SpacingRuleTest {
    private val handPadded = Regex(
        """Column\(\s*Modifier(\s*\.fillMaxWidth\(\))?\s*\.padding\((start = 16\.dp, end = 16\.dp|horizontal = 16\.dp)""",
    )

    /** Where it's not a block in a section: the shared blocks themselves, a screen's header and the welcome's bar. */
    private val allowed = setOf("Controls.kt", "DebugConsole.kt", "WelcomeScreen.kt")

    @Test
    fun `no block in a section is padded by hand`() {
        val ui = File("src/main/java/io/github/dragjon/eigentone/ui")
        assertTrue("UI sources not found from ${File(".").absolutePath}", ui.isDirectory)
        val found = ui.listFiles { f -> f.extension == "kt" && f.name !in allowed }.orEmpty().flatMap { file ->
            val text = file.readText()
            handPadded.findAll(text).map { m -> "${file.name}:${text.substring(0, m.range.first).count { it == '\n' } + 1}" }.toList()
        }
        assertTrue("Use SettingBlock or VisualBlock instead of padding these by hand: $found", found.isEmpty())
    }
}
