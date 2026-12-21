package pl.cuyer.rusthub.presentation.features.electricity.editor

import pl.cuyer.rusthub.domain.model.electricity.ElectricityRules
import pl.cuyer.rusthub.domain.model.electricity.ElementSettings
import pl.cuyer.rusthub.domain.model.electricity.RuleKeys
import pl.cuyer.rusthub.domain.model.electricity.WaterSource

/** A setting the element sheet can show; the order is the sheet's. */
enum class SettingKind {
    LABEL,
    BRANCH_AMOUNT,
    TIMER_SECONDS,
    COUNTER_TARGET,
    RF_FREQUENCY,
    SWITCHED_ON,
    WATER_SOURCE,
    WIND_PERCENT,
    START_LEVEL,
}

/**
 * Which settings each part offers, their ranges and their defaults, read from the rule keys
 * and clamps the engine's entities use (doc §10.2): a setting is offered only where the
 * engine reads it, and a default is what the entity uses when the setting is empty.
 */
object ElementSettingsSpec {

    private const val BRANCH = "electrical.branch"
    private const val TIMER = "electric.timer"
    private const val COUNTER = "electric.counter"
    private const val RF_BROADCASTER = "electric.rf.broadcaster"
    private const val RF_RECEIVER = "electric.rf.receiver"
    private const val PUMP = "waterpump"
    private const val WINDMILL = "generator.wind.scrap"

    /** `ElectricSwitch` and its fluid switch, and the generator saved running (§7.3). */
    private val switches =
        setOf("electric.switch", "smart.switch", "fluid.switch", "electric.fuelgenerator.small")

    /** Wood furnaces: lit is their switch, and a plan lights them unless told not to (§11.9). */
    val litFurnaces = setOf("furnace", "furnace.large")

    private val batteries = setOf(
        "electric.battery.rechargable.small",
        "electric.battery.rechargable.medium",
        "electric.battery.rechargable.large",
    )

    /** `LiquidContainer` and its subclasses: they start with a level of a water source. */
    private val containers = setOf(
        "water.barrel",
        "hitchtroughcombo",
        "water.catcher.small",
        "water.catcher.large",
        "water.purifier",
        "powered.water.purifier",
    )

    /** The windmill's and the stores' own `coerceIn(0, 100)`. */
    private val percent = 0..100

    fun kinds(shortName: String): List<SettingKind> =
        SettingKind.entries.filter { offers(it, shortName) }

    /** The values the engine keeps, where it clamps; null where it takes any value. */
    fun range(kind: SettingKind, shortName: String, rules: ElectricityRules): IntRange? {
        if (!offers(kind, shortName)) return null
        return when (kind) {
            SettingKind.BRANCH_AMOUNT ->
                rules.int(RuleKeys.BRANCH_MINIMUM_AMOUNT)..rules.int(RuleKeys.BRANCH_MAXIMUM_AMOUNT)
            SettingKind.COUNTER_TARGET ->
                rules.int(RuleKeys.COUNTER_MINIMUM_TARGET)..rules.int(RuleKeys.COUNTER_MAXIMUM)
            SettingKind.RF_FREQUENCY ->
                rules.int(RuleKeys.RF_MIN_FREQUENCY)..rules.int(RuleKeys.RF_MAX_FREQUENCY)
            SettingKind.WIND_PERCENT, SettingKind.START_LEVEL -> percent
            // The game takes any finite timer length (§7.16).
            SettingKind.LABEL, SettingKind.TIMER_SECONDS, SettingKind.SWITCHED_ON,
            SettingKind.WATER_SOURCE -> null
        }
    }

    /** What a new element starts with: the entity's own fallback for each offered setting. */
    fun defaults(shortName: String, rules: ElectricityRules): ElementSettings {
        fun offered(kind: SettingKind) = offers(kind, shortName)
        return ElementSettings(
            branchAmount = rules.int(RuleKeys.BRANCH_DEFAULT_AMOUNT)
                .takeIf { offered(SettingKind.BRANCH_AMOUNT) },
            timerSeconds = rules.int(RuleKeys.TIMER_DEFAULT_SECONDS)
                .takeIf { offered(SettingKind.TIMER_SECONDS) },
            counterTarget = rules.int(RuleKeys.COUNTER_DEFAULT_TARGET)
                .takeIf { offered(SettingKind.COUNTER_TARGET) },
            rfFrequency = rfDefault(shortName, rules).takeIf { offered(SettingKind.RF_FREQUENCY) },
            waterSource = WaterSource.FRESH.takeIf { offered(SettingKind.WATER_SOURCE) },
            windPercent = rules.param(RuleKeys.WINDMILL_DEFAULT_WIND_PERCENT).coerceIn(0.0, 100.0)
                .toInt()
                .takeIf { offered(SettingKind.WIND_PERCENT) },
            switchedOn = shortName in litFurnaces,
        )
    }

    private fun offers(kind: SettingKind, shortName: String): Boolean = when (kind) {
        SettingKind.LABEL -> true
        SettingKind.BRANCH_AMOUNT -> shortName == BRANCH
        SettingKind.TIMER_SECONDS -> shortName == TIMER
        SettingKind.COUNTER_TARGET -> shortName == COUNTER
        SettingKind.RF_FREQUENCY -> shortName == RF_BROADCASTER || shortName == RF_RECEIVER
        SettingKind.SWITCHED_ON -> shortName in switches || shortName in litFurnaces
        SettingKind.WATER_SOURCE -> shortName == PUMP || shortName in containers
        SettingKind.WIND_PERCENT -> shortName == WINDMILL
        SettingKind.START_LEVEL -> shortName in batteries || shortName in containers
    }

    /** The rule's frequency, clamped as `RfRegistry.clampFrequency` clamps it (§7.27). */
    private fun rfDefault(shortName: String, rules: ElectricityRules): Int {
        val key = if (shortName == RF_RECEIVER) {
            RuleKeys.RF_RECEIVER_FREQUENCY
        } else {
            RuleKeys.RF_BROADCASTER_FREQUENCY
        }
        val frequency = rules.int(key)
        val min = rules.int(RuleKeys.RF_MIN_FREQUENCY)
        val max = rules.int(RuleKeys.RF_MAX_FREQUENCY)
        return if (frequency < min) min else if (frequency > max) max else frequency
    }

    private fun ElectricityRules.int(key: String): Int = param(key).toInt()
}
