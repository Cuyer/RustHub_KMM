package pl.cuyer.rusthub.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.toArgb
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.assertEquals

/**
 * What Android draws before or outside Compose (the splash, the widget picker's preview, the
 * window behind the licences screen) takes its colours from XML, where a change of scheme does
 * not reach. This holds those files to the schemes.
 */
class ThemeColorResourcesTest {
    private val res = listOf(File(".."), File(".")).map { File(it, "androidApp/src/main/res") }
        .first { it.isDirectory }

    @Test
    fun `by day the XML colours are the light scheme's`() = assertMirrors("values", lightScheme)

    @Test
    fun `by night the XML colours are the dark scheme's`() =
        assertMirrors("values-night", darkScheme)

    private fun assertMirrors(folder: String, scheme: ColorScheme) {
        val expected = mapOf(
            "splash_background" to scheme.background,
            "oss_background" to scheme.background,
            "widget_preview_background" to scheme.surface,
            "widget_preview_on_surface_variant" to scheme.onSurfaceVariant,
            "widget_preview_accent" to scheme.primary,
        ).mapValues { (_, color) -> "#%06X".format(color.toArgb() and 0xFFFFFF) }
        assertEquals(expected, colors(folder))
    }

    private fun colors(folder: String): Map<String, String> {
        val nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(File(res, "$folder/colors.xml")).getElementsByTagName("color")
        return (0 until nodes.length).map { nodes.item(it) as Element }
            .associate { it.getAttribute("name") to it.textContent.trim().uppercase() }
    }
}
