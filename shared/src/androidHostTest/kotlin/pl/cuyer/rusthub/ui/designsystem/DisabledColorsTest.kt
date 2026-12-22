package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.runtime.AbstractApplier
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Composition
import androidx.compose.runtime.Recomposer
import androidx.compose.ui.graphics.Color
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import pl.cuyer.rusthub.ui.feature.raid.playerRowColors
import pl.cuyer.rusthub.ui.feature.subscription.planCardColors
import pl.cuyer.rusthub.ui.theme.appElevatedCardColors
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.assertEquals

/**
 * Material's disabled rows and cards sit on the ground of the enabled ones, but naming only the
 * enabled colour left them on Material's own `surface`: a lit gap among tinted neighbours.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class DisabledColorsTest {
    private val ground = Color(0xFF336699)

    @Test
    fun `a disabled row keeps the ground of the rows around it`() {
        val colors = composed { AppListItemDefaults.colors(containerColor = ground) }

        assertEquals(ground, colors.disabledContainerColor)
    }

    @Test
    fun `a disabled settings row keeps the ground of its group`() {
        val colors = composed { SettingsGroupDefaults.rowColors(containerColor = ground) }

        assertEquals(ground, colors.disabledContainerColor)
    }

    /** The line under a disabled row says why it is off, so it is not dimmed with the row. */
    @Test
    fun `the reason under a disabled settings row stays readable`() {
        val colors = composed { SettingsGroupDefaults.rowColors() }

        assertEquals(colors.supportingContentColor, colors.disabledSupportingContentColor)
    }

    @Test
    fun `a disabled card keeps the ground of the cards around it`() {
        val colors = composed { appElevatedCardColors(containerColor = ground) }

        assertEquals(ground, colors.disabledContainerColor)
    }

    /** Its card is disabled because it is not for sale, not because it is unavailable. */
    @Test
    fun `the plan already held reads like a plan on sale`() {
        val colors = composed { planCardColors(selected = false, current = true) }

        assertEquals(colors.contentColor, colors.disabledContentColor)
    }

    @Test
    fun `a plan that cannot be bought is dimmed`() {
        val colors = composed { planCardColors(selected = false, current = false) }

        assertEquals(colors.contentColor.copy(alpha = 0.38f), colors.disabledContentColor)
    }

    /** Its row is disabled because there is nothing left to pick. */
    @Test
    fun `a player already on the raid reads like one to pick`() {
        val colors = composed { playerRowColors(checked = true, alreadyAdded = true) }

        assertEquals(colors.contentColor, colors.disabledContentColor)
        assertEquals(colors.containerColor, colors.disabledContainerColor)
    }

    @Test
    fun `a player who cannot be picked right now is dimmed`() {
        val colors = composed { playerRowColors(checked = true, alreadyAdded = false) }

        assertEquals(colors.contentColor.copy(alpha = 0.38f), colors.disabledContentColor)
    }

    /** What [content] returns when composed once, with no screen behind it. */
    private fun <T : Any> composed(content: @Composable () -> T): T {
        lateinit var result: T
        val composition = Composition(NoNodes, Recomposer(EmptyCoroutineContext))
        composition.setContent { result = content() }
        composition.dispose()
        return result
    }

    private object NoNodes : AbstractApplier<Unit>(Unit) {
        override fun insertTopDown(index: Int, instance: Unit) = Unit
        override fun insertBottomUp(index: Int, instance: Unit) = Unit
        override fun remove(index: Int, count: Int) = Unit
        override fun move(from: Int, to: Int, count: Int) = Unit
        override fun onClear() = Unit
    }
}
