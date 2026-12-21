package pl.cuyer.rusthub.presentation.features.electricity.editor

import pl.cuyer.rusthub.data.electricity.CatalogFixtures
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.ElectricityRules
import pl.cuyer.rusthub.domain.model.electricity.ElementSettings
import pl.cuyer.rusthub.domain.model.electricity.IoKind
import pl.cuyer.rusthub.domain.model.electricity.PlacedElement
import pl.cuyer.rusthub.domain.model.electricity.RuleKeys
import pl.cuyer.rusthub.domain.model.electricity.WaterSource
import pl.cuyer.rusthub.domain.usecase.electricity.ReadElectricityPlanUseCase
import pl.cuyer.rusthub.presentation.features.electricity.editor.SettingKind.BRANCH_AMOUNT
import pl.cuyer.rusthub.presentation.features.electricity.editor.SettingKind.COUNTER_TARGET
import pl.cuyer.rusthub.presentation.features.electricity.editor.SettingKind.LABEL
import pl.cuyer.rusthub.presentation.features.electricity.editor.SettingKind.RF_FREQUENCY
import pl.cuyer.rusthub.presentation.features.electricity.editor.SettingKind.START_LEVEL
import pl.cuyer.rusthub.presentation.features.electricity.editor.SettingKind.SWITCHED_ON
import pl.cuyer.rusthub.presentation.features.electricity.editor.SettingKind.TIMER_SECONDS
import pl.cuyer.rusthub.presentation.features.electricity.editor.SettingKind.WATER_SOURCE
import pl.cuyer.rusthub.presentation.features.electricity.editor.SettingKind.WIND_PERCENT
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.assertNull

class ElementSettingsSpecTest {

    private val rules = ElectricityRules.Default
    private val spec = ElementSettingsSpec

    @Test
    fun `the branch offers its amount, the timer its length, the counter its target`() {
        assertEquals(listOf(LABEL, BRANCH_AMOUNT), spec.kinds("electrical.branch"))
        assertEquals(listOf(LABEL, TIMER_SECONDS), spec.kinds("electric.timer"))
        assertEquals(listOf(LABEL, COUNTER_TARGET), spec.kinds("electric.counter"))
    }

    @Test
    fun `RF parts offer a frequency, switches an on state, the pump a water source`() {
        assertEquals(listOf(LABEL, RF_FREQUENCY), spec.kinds("electric.rf.broadcaster"))
        assertEquals(listOf(LABEL, RF_FREQUENCY), spec.kinds("electric.rf.receiver"))
        listOf("electric.switch", "smart.switch", "fluid.switch", "electric.fuelgenerator.small")
            .forEach { assertEquals(listOf(LABEL, SWITCHED_ON), spec.kinds(it), it) }
        assertEquals(listOf(LABEL, WATER_SOURCE), spec.kinds("waterpump"))
        assertEquals(listOf(LABEL, WIND_PERCENT), spec.kinds("generator.wind.scrap"))
    }

    @Test
    fun `a wood furnace offers lit, on by default, and an electric one does not`() {
        for (furnace in listOf("furnace", "furnace.large")) {
            assertTrue(SettingKind.SWITCHED_ON in ElementSettingsSpec.kinds(furnace), furnace)
            assertTrue(ElementSettingsSpec.defaults(furnace, rules).switchedOn, furnace)
        }
        assertTrue(SettingKind.SWITCHED_ON !in ElementSettingsSpec.kinds("electric.furnace"))
        assertTrue(!ElementSettingsSpec.defaults("electric.switch", rules).switchedOn)
    }

    @Test
    fun `batteries and water containers offer a start level`() {
        listOf(
            "electric.battery.rechargable.small", "electric.battery.rechargable.medium",
            "electric.battery.rechargable.large",
        ).forEach { assertEquals(listOf(LABEL, START_LEVEL), spec.kinds(it), it) }
        listOf(
            "water.barrel", "hitchtroughcombo", "water.catcher.small", "water.catcher.large",
            "water.purifier", "powered.water.purifier",
        ).forEach { assertEquals(listOf(LABEL, WATER_SOURCE, START_LEVEL), spec.kinds(it), it) }
    }

    @Test
    fun `every element offers a label`() {
        (CatalogFixtures.all.keys + "gone.item").forEach {
            assertEquals(LABEL, spec.kinds(it).first(), it)
        }
        assertEquals(listOf(LABEL), spec.kinds("ceilinglight"))
    }

    @Test
    fun `defaults are the engine's own defaults`() {
        fun default(key: String) = rules.param(key).toInt()

        val branch = spec.defaults("electrical.branch", rules).branchAmount

        assertEquals(default(RuleKeys.BRANCH_DEFAULT_AMOUNT), branch)
        assertEquals(2, branch)
        assertEquals(10, spec.defaults("electric.timer", rules).timerSeconds)
        assertEquals(10, spec.defaults("electric.counter", rules).counterTarget)
        // The game's 0 sits below the lowest frequency, and the entities clamp it up (§7.27).
        assertEquals(1, spec.defaults("electric.rf.broadcaster", rules).rfFrequency)
        assertEquals(1, spec.defaults("electric.rf.receiver", rules).rfFrequency)
        assertEquals(50, spec.defaults("generator.wind.scrap", rules).windPercent)
        assertEquals(WaterSource.FRESH, spec.defaults("waterpump", rules).waterSource)
        assertEquals(
            ElementSettings(waterSource = WaterSource.FRESH),
            spec.defaults("water.barrel", rules),
        )
        assertEquals(ElementSettings(), spec.defaults("electric.switch", rules))
        assertEquals(ElementSettings(), spec.defaults("ceilinglight", rules))
    }

    @Test
    fun `a new element with its defaults reads as one with no settings`() {
        val read = ReadElectricityPlanUseCase()
        val catalog = CatalogFixtures.all

        fun plan(component: String, settings: ElementSettings): ElectricityPlan {
            val bare = ElectricityPlan(
                id = "p", name = "Plan", createdAtMs = 0, updatedAtMs = 0,
                elements = listOf(
                    PlacedElement("s", "test.source", 0f, 0f),
                    PlacedElement("x", component, 0f, 0f, settings),
                ),
            )
            val input = catalog.getValue(component).inputs
                .firstOrNull { it.kind == IoKind.ELECTRIC }
                ?: return bare
            val wired = PlanEdits.connect(
                bare, catalog, PortRef("s", "Power Out A"), PortRef("x", input.name),
            )
            return (wired as ConnectResult.Connected).plan
        }

        catalog.keys.filter { spec.kinds(it).size > 1 }.forEach { shortName ->
            assertEquals(
                read(plan(shortName, ElementSettings()), catalog, rules).snapshot,
                read(plan(shortName, spec.defaults(shortName, rules)), catalog, rules).snapshot,
                shortName,
            )
        }
    }

    @Test
    fun `ranges are the ones the engine clamps to`() {
        assertEquals(1..10_000_000, spec.range(BRANCH_AMOUNT, "electrical.branch", rules))
        assertEquals(1..999, spec.range(COUNTER_TARGET, "electric.counter", rules))
        assertEquals(1..999_999, spec.range(RF_FREQUENCY, "electric.rf.receiver", rules))
        assertEquals(0..100, spec.range(WIND_PERCENT, "generator.wind.scrap", rules))
        assertEquals(0..100, spec.range(START_LEVEL, "water.barrel", rules))
        // The game takes any finite timer length (§7.16), so the planner sets no range.
        assertNull(spec.range(TIMER_SECONDS, "electric.timer", rules))
        assertNull(spec.range(LABEL, "electric.timer", rules))
        assertNull(spec.range(BRANCH_AMOUNT, "electric.timer", rules))
    }
}
