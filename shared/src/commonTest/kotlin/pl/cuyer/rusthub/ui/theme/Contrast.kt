package pl.cuyer.rusthub.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.test.assertTrue

/** WCAG 1.4.3: the least contrast text may have on its ground. */
internal const val TEXT_FLOOR = 4.5f

/** WCAG 1.4.11: the least contrast a graphic that carries meaning may have on its ground. */
internal const val GRAPHIC_FLOOR = 3f

/** The WCAG 2.1 contrast ratio of two opaque colours, 1 to 21. */
internal fun contrast(one: Color, other: Color): Float {
    val lighter = maxOf(one.luminance(), other.luminance())
    val darker = minOf(one.luminance(), other.luminance())
    return (lighter + 0.05f) / (darker + 0.05f)
}

/** One colour drawn on another, and the contrast the pair owes. */
internal data class ContrastCase(
    val name: String,
    val color: Color,
    val ground: Color,
    val floor: Float,
)

/** Fails naming every pair under its floor, not only the first. */
internal fun assertContrast(cases: List<ContrastCase>) {
    val failures = cases.mapNotNull { case ->
        val ratio = contrast(case.color, case.ground)
        "${case.name}: $ratio, owes ${case.floor}".takeIf { ratio < case.floor }
    }
    assertTrue(failures.isEmpty(), failures.joinToString("\n", prefix = "\n"))
}
