package dev.pager.companion

import java.io.ByteArrayInputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PagerThemesTest {
    private val colors = listOf(
        "303446", "292c3c", "414559", "51576d", "626880", "c6d0f5", "f2d5cf", "babbf1",
        "e78284", "ef9f76", "e5c890", "a6d189", "81c8be", "8caaee", "ca9ee6", "eebebe",
    )

    @Test
    fun importsCurrentBase16AndRestoresItsSavedRecord() {
        val yaml = """
            system: "base16"
            name: 'Austin''s theme'
            author: "Example"
            variant: "dark"
            palette:
        """.trimIndent() + "\n" + palette(indent = "  ", prefix = "#")

        val theme = requireNotNull(readBase16Theme(yaml.byteInputStream()))
        assertEquals("Austin's theme", theme.name)
        assertEquals("Example", theme.author)
        assertEquals(colors, theme.hexColors)
        assertTrue(theme.dark)
        assertEquals(theme, PagerTheme.fromRecord(theme.record()))
    }

    @Test
    fun acceptsLegacyLayoutAndUsesBackgroundToDetermineVariant() {
        val legacy = "scheme: Paper\n" + palette().replace("303446", "ffffff")
        val theme = requireNotNull(parseBase16Theme(legacy))
        assertEquals("Paper", theme.name)
        assertFalse(theme.dark)
    }

    @Test
    fun rejectsNonBase16FilesAndInvalidPalettes() {
        val yaml = "name: Example\n" + palette()
        assertNull(parseBase16Theme("system: base24\n$yaml"))
        assertNull(parseBase16Theme(yaml.replace("303446", "wrong")))
        assertNull(parseBase16Theme(yaml.substringBeforeLast('\n')))
        assertNull(parseBase16Theme(yaml + "\nbase00: '000000'"))
        assertNull(readBase16Theme(ByteArrayInputStream(ByteArray(65_537))))
    }

    private fun palette(indent: String = "", prefix: String = "") =
        colors.mapIndexed { index, color ->
            "${indent}base%02X: \"$prefix$color\" # palette entry".format(index)
        }.joinToString("\n")
}
