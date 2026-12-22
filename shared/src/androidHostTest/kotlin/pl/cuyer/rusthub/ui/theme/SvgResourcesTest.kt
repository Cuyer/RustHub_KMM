package pl.cuyer.rusthub.ui.theme

import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Xcode draws our SVGs with Apple's CoreSVG, which places or drops parts of a picture when it
 * uses what is listed here. Browsers and Android draw the same file well, so only an iPhone
 * shows the fault: China had no stars there and South Korea lacked most of its trigrams.
 */
class SvgResourcesTest {
    @Test
    fun `no picture uses what CoreSVG draws wrong`() {
        val pictures = File("src/commonMain/moko-resources/images").walk()
            .filter { it.extension == "svg" }.toList()
        assertTrue(pictures.isNotEmpty())
        assertEquals(
            emptyMap(),
            pictures.associate { it.name to faults(it) }.filterValues { it.isNotEmpty() },
        )
    }

    private fun faults(svg: File): List<String> {
        val nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(svg)
            .getElementsByTagName("*")
        val elements = (0 until nodes.length).map { nodes.item(it) as Element }
        val uses = elements.filter { it.tagName == "use" }
        val used = uses.map { it.getAttribute("xlink:href").removePrefix("#") }
        val moved = elements.filter { it.hasAttribute("transform") }
        return buildList {
            if (uses.any { use -> listOf("x", "y", "width", "height").any(use::hasAttribute) }) {
                add("x, y, width or height on <use>")
            }
            if (moved.any { it.getAttribute("id") in used }) add("<use> of a transformed element")
            if (moved.any { it.hasAttribute("clip-path") }) add("clip-path next to transform")
            if (elements.any { it.tagName == "marker" }) add("<marker>")
        }
    }
}
