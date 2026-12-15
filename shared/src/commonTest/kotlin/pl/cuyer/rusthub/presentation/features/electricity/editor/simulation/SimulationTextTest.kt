package pl.cuyer.rusthub.presentation.features.electricity.editor.simulation

import pl.cuyer.rusthub.domain.model.electricity.SimulationEvent
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType
import pl.cuyer.rusthub.ui.feature.electricity.editor.formatClock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame

class SimulationTextTest {

    // A resource-free host gives every StringResource the same placeholder ID, so equality
    // cannot tell them apart; the generated properties are stable instances, so identity can.
    @Test
    fun `every event type has text`() {
        val texts = SimulationEventType.entries.map { eventText(SimulationEvent(0.0, "e", it)) }

        texts.forEachIndexed { index, text ->
            texts.forEachIndexed { other, otherText ->
                if (index != other) assertNotSame(text, otherText)
            }
        }
    }

    @Test
    fun `game time pads hours and minutes`() {
        assertEquals("06:00", formatClock(6.0))
        assertEquals("23:59", formatClock(23.99))
    }
}
