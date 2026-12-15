package pl.cuyer.rusthub.data.electricity

import pl.cuyer.rusthub.data.electricity.engine.EntitySpec
import pl.cuyer.rusthub.data.electricity.engine.IoEntity
import pl.cuyer.rusthub.data.electricity.engine.IoEntityFactory
import pl.cuyer.rusthub.data.electricity.engine.PartMap
import pl.cuyer.rusthub.data.electricity.engine.Simulation
import pl.cuyer.rusthub.data.electricity.engine.entity.GenericSource
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.IoKind
import pl.cuyer.rusthub.domain.model.electricity.IoPort
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction
import pl.cuyer.rusthub.domain.model.electricity.PortDirection
import pl.cuyer.rusthub.domain.model.electricity.WaterSource
import kotlin.math.floor

/**
 * A root source of 10 rW whose output turns off and on every [periodSeconds] ([PERIOD_SECONDS]
 * unless built from [component3], [component37] or [component53]).
 */
class TestPulseSource(
    spec: EntitySpec,
    private val periodSeconds: Double = PERIOD_SECONDS,
) : GenericSource(spec) {
    private var outputOn = true

    override fun onStart() = host.invokeRepeating(this, PULSE, periodSeconds, periodSeconds)

    override fun copyStateFrom(source: IoEntity, parts: PartMap) {
        super.copyStateFrom(source, parts)
        outputOn = (source as TestPulseSource).outputOn
    }

    override fun getCurrentEnergy(): Int = if (outputOn) maximalPowerOutput() else 0

    override fun onInvoke(method: String) {
        if (method != PULSE) return super.onInvoke(method)
        outputOn = !outputOn
        markDirty()
    }

    /** Toggle pauses the pulse, or resumes it. */
    override fun onPlayerAction(action: PlayerAction) {
        if (action !is PlayerAction.Toggle) return
        if (host.isInvoking(this, PULSE)) {
            host.cancelInvoke(this, PULSE)
        } else {
            host.invokeRepeating(this, PULSE, periodSeconds, periodSeconds)
        }
    }

    companion object {
        const val PERIOD_SECONDS = 60.0
        private const val PULSE = "Pulse"

        val component = ElectricityComponent(
            shortName = "test.pulse",
            name = "Test Pulse Source",
            iconUrl = null,
            kinds = setOf(IoKind.ELECTRIC),
            consumption = null,
            generation = 10,
            ports = listOf(IoPort("Power Out", PortDirection.OUTPUT, IoKind.ELECTRIC)),
        )
        val component3 = component.copy(shortName = "test.pulse.3", name = "Test Pulse 3 s")
        val component37 = component.copy(shortName = "test.pulse.37", name = "Test Pulse 37 s")
        val component53 = component.copy(shortName = "test.pulse.53", name = "Test Pulse 53 s")
    }
}

/** Stores something: its level is 100 − whole in-game minutes since the start, at least 0. */
class TestTank(spec: EntitySpec) : IoEntity(spec) {
    override fun levelPercent(): Int {
        val minutes = floor(host.clock.elapsedHours(host.gameSeconds) * 60 + 1e-9)
        return (100 - minutes.toInt()).coerceAtLeast(0)
    }

    companion object {
        val component = ElectricityComponent(
            shortName = "test.tank",
            name = "Test Tank",
            iconUrl = null,
            kinds = setOf(IoKind.ELECTRIC),
            consumption = null,
            generation = null,
            ports = listOf(IoPort("Power In", PortDirection.INPUT, IoKind.ELECTRIC)),
        )
    }
}

/** A root source of 10 rW that starts off; each Toggle turns it on or off. */
class TestLever(spec: EntitySpec) : GenericSource(spec) {
    private var outputOn = false

    override fun getCurrentEnergy(): Int = if (outputOn) maximalPowerOutput() else 0

    override fun copyStateFrom(source: IoEntity, parts: PartMap) {
        super.copyStateFrom(source, parts)
        outputOn = (source as TestLever).outputOn
    }

    override fun onPlayerAction(action: PlayerAction) {
        if (action !is PlayerAction.Toggle) return
        outputOn = !outputOn
        markDirty()
    }

    companion object {
        val component = ElectricityComponent(
            shortName = "test.lever",
            name = "Test Lever",
            iconUrl = null,
            kinds = setOf(IoKind.ELECTRIC),
            consumption = null,
            generation = 10,
            ports = listOf(IoPort("Power Out", PortDirection.OUTPUT, IoKind.ELECTRIC)),
        )
    }
}

/**
 * A water consumer (doc §7.35): On while any water reaches it, it draws its consumption, 5 ml
 * a second (`test.tap.big`: 20), and keeps the liquid a container says it draws.
 */
class TestTap(spec: EntitySpec) : IoEntity(spec) {
    var drawing: WaterSource? = null
        private set

    override fun updateFromInput(inputAmount: Int, inputSlot: Int) {
        super.updateFromInput(inputAmount, inputSlot)
        isOn = currentEnergy > 0
    }

    override fun desiredPower(inputIndex: Int): Int = if (isOn) consumptionAmount() else 0

    override fun setFuelType(liquid: WaterSource?, source: IoEntity?) {
        drawing = liquid
    }

    override fun copyStateFrom(source: IoEntity, parts: PartMap) {
        super.copyStateFrom(source, parts)
        drawing = (source as TestTap).drawing
    }

    companion object {
        val component = ElectricityComponent(
            shortName = "test.tap",
            name = "Test Tap",
            iconUrl = null,
            kinds = setOf(IoKind.FLUID),
            consumption = 5,
            generation = null,
            ports = listOf(IoPort("Water In", PortDirection.INPUT, IoKind.FLUID)),
        )
        val big =
            component.copy(shortName = "test.tap.big", name = "Big Test Tap", consumption = 20)
    }
}

/** Turns the lever [leverId] on for half a second, then off for half a second. */
fun Simulation.pulse(leverId: String) {
    act(PlayerAction.Toggle(leverId))
    advanceSeconds(0.5)
    act(PlayerAction.Toggle(leverId))
    advanceSeconds(0.5)
}

/** Builds the test entities, and anything else as the app does. */
fun testFactory(spec: EntitySpec): IoEntity? = when (spec.component.shortName) {
    TestPulseSource.component.shortName -> TestPulseSource(spec)
    TestPulseSource.component3.shortName -> TestPulseSource(spec, periodSeconds = 3.0)
    TestPulseSource.component37.shortName -> TestPulseSource(spec, periodSeconds = 37.0)
    TestPulseSource.component53.shortName -> TestPulseSource(spec, periodSeconds = 53.0)
    TestTank.component.shortName -> TestTank(spec)
    TestLever.component.shortName -> TestLever(spec)
    TestTap.component.shortName, TestTap.big.shortName -> TestTap(spec)
    else -> IoEntityFactory.create(spec)
}
