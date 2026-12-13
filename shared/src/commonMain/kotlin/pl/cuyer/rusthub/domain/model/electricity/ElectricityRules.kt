package pl.cuyer.rusthub.domain.model.electricity

/**
 * Every game number the engine uses, keyed `<GameClass>.<field>` or `<shortName>.<field>`.
 * Each default cites its section of docs/electricity-planner.md; Remote Config's
 * `ELECTRICITY_RULES` corrects them through [withOverrides].
 */
data class ElectricityRules(val params: Map<String, Double>) {

    fun param(key: String): Double =
        params[key] ?: throw IllegalStateException("Missing electricity rule $key")

    /** Applies overrides for known keys with finite values; anything else is ignored. */
    fun withOverrides(overrides: Map<String, Double>): ElectricityRules =
        copy(
            params = params +
                overrides.filter { (key, value) -> key in params && value.isFinite() },
        )

    companion object {
        val Default = ElectricityRules(
            mapOf(
                // §3.7
                RuleKeys.FRAMES_PER_SECOND to 60.0,
                RuleKeys.RESPONSE_TIME_SECONDS to 0.1,
                RuleKeys.ROOT_START_DELAY_SECONDS to 1.0,
                RuleKeys.FLICKER_CHANGES to 5.0,
                RuleKeys.FLICKER_WINDOW_SECONDS to 1.0,
                // §4.1
                RuleKeys.DAY_SECONDS to 2700.0,
                RuleKeys.NIGHT_SECONDS to 900.0,
                RuleKeys.SUNRISE_HOUR to 6.0,
                RuleKeys.SUNSET_HOUR to 18.0,
                // §7.1
                RuleKeys.SOLAR_DOT_MINIMUM to 0.1,
                RuleKeys.SOLAR_DOT_MAXIMUM to 0.6,
                RuleKeys.SOLAR_FIRST_SUN_UPDATE_SECONDS to 9.0,
                RuleKeys.SOLAR_SUN_UPDATE_SECONDS to 5.0,
                RuleKeys.SOLAR_SUN_UPDATE_JITTER_SECONDS to 2.0,
                // §7.2
                RuleKeys.WINDMILL_FIRST_WIND_UPDATE_SECONDS to 1.0,
                RuleKeys.WINDMILL_DEFAULT_WIND_PERCENT to 50.0,
                // §7.5
                RuleKeys.BATTERY_MAXIMUM_INBOUND_ENERGY_RATIO to 4.0,
                RuleKeys.BATTERY_CHARGE_RATIO to 0.8,
                RuleKeys.BATTERY_TICK_RATE_SECONDS to 1.0,
                RuleKeys.BATTERY_DISCHARGE_CHECK_SECONDS to 1.0,
                RuleKeys.BATTERY_DISCHARGE_MINIMUM_CHARGE to 5.0,
                RuleKeys.BATTERY_OUTPUT_MINIMUM_CHARGE to 1.0,
                RuleKeys.BATTERY_FULL_CHARGE_OUTPUT to 1.0,
                RuleKeys.BATTERY_FULL_CHARGE_ROUNDING_SECONDS to 60.0,
                RuleKeys.BATTERY_INPUT_HISTORY_SIZE to 5.0,
                "electric.battery.rechargable.small.maxOutput" to 15.0,
                "electric.battery.rechargable.small.maxCapactiySeconds" to 24_000.0,
                "electric.battery.rechargable.medium.maxOutput" to 50.0,
                "electric.battery.rechargable.medium.maxCapactiySeconds" to 540_000.0,
                "electric.battery.rechargable.large.maxOutput" to 100.0,
                "electric.battery.rechargable.large.maxCapactiySeconds" to 1_440_000.0,
                // §7.7
                RuleKeys.BRANCH_DEFAULT_AMOUNT to 2.0,
                RuleKeys.BRANCH_MINIMUM_AMOUNT to 1.0,
                RuleKeys.BRANCH_MAXIMUM_AMOUNT to 10_000_000.0,
                // §7.8
                RuleKeys.BACKTRACKING to 8.0,
                // §7.13
                RuleKeys.XOR_UPDATE_FLAGS_DELAY_SECONDS to 0.1,
                // §7.15
                RuleKeys.COUNTER_DEFAULT_TARGET to 10.0,
                RuleKeys.COUNTER_MINIMUM_TARGET to 1.0,
                RuleKeys.COUNTER_MAXIMUM to 999.0,
                RuleKeys.COUNTER_RESET_TARGET to 0.0,
                // §7.16
                RuleKeys.TIMER_DEFAULT_SECONDS to 10.0,
                RuleKeys.TIMER_MINIMUM_SECONDS to 1.0,
                RuleKeys.TIMER_ADVANCE_SECONDS to 0.1,
            ),
        )
    }
}

object RuleKeys {
    const val FRAMES_PER_SECOND = "Engine.framesPerSecond"
    const val RESPONSE_TIME_SECONDS = "Engine.responseTimeSeconds"
    const val ROOT_START_DELAY_SECONDS = "Engine.rootStartDelaySeconds"
    const val FLICKER_CHANGES = "Engine.flickerChanges"
    const val FLICKER_WINDOW_SECONDS = "Engine.flickerWindowSeconds"
    const val DAY_SECONDS = "Clock.daySeconds"
    const val NIGHT_SECONDS = "Clock.nightSeconds"
    const val SUNRISE_HOUR = "Clock.sunriseHour"
    const val SUNSET_HOUR = "Clock.sunsetHour"
    const val SOLAR_DOT_MINIMUM = "SolarPanel.dot_minimum"
    const val SOLAR_DOT_MAXIMUM = "SolarPanel.dot_maximum"
    const val SOLAR_FIRST_SUN_UPDATE_SECONDS = "SolarPanel.firstSunUpdateSeconds"
    const val SOLAR_SUN_UPDATE_SECONDS = "SolarPanel.sunUpdateSeconds"
    const val SOLAR_SUN_UPDATE_JITTER_SECONDS = "SolarPanel.sunUpdateJitterSeconds"
    const val WINDMILL_FIRST_WIND_UPDATE_SECONDS = "ElectricWindmill.firstWindUpdateSeconds"
    const val WINDMILL_DEFAULT_WIND_PERCENT = "ElectricWindmill.defaultWindPercent"
    const val BATTERY_MAXIMUM_INBOUND_ENERGY_RATIO = "ElectricBattery.maximumInboundEnergyRatio"
    const val BATTERY_CHARGE_RATIO = "ElectricBattery.chargeRatio"
    const val BATTERY_TICK_RATE_SECONDS = "ElectricBattery.tickRateSeconds"
    const val BATTERY_DISCHARGE_CHECK_SECONDS = "ElectricBattery.dischargeCheckSeconds"
    const val BATTERY_DISCHARGE_MINIMUM_CHARGE = "ElectricBattery.dischargeMinimumCharge"
    const val BATTERY_OUTPUT_MINIMUM_CHARGE = "ElectricBattery.outputMinimumCharge"
    const val BATTERY_FULL_CHARGE_OUTPUT = "ElectricBattery.fullChargeOutput"
    const val BATTERY_FULL_CHARGE_ROUNDING_SECONDS = "ElectricBattery.fullChargeRoundingSeconds"
    const val BATTERY_INPUT_HISTORY_SIZE = "ElectricBattery.inputHistorySize"
    const val BRANCH_DEFAULT_AMOUNT = "ElectricalBranch.branchAmount"
    const val BRANCH_MINIMUM_AMOUNT = "ElectricalBranch.minimumBranchAmount"
    const val BRANCH_MAXIMUM_AMOUNT = "ElectricalBranch.maximumBranchAmount"
    const val BACKTRACKING = "IOEntity.backtracking"
    const val XOR_UPDATE_FLAGS_DELAY_SECONDS = "XORSwitch.updateFlagsDelaySeconds"
    const val COUNTER_DEFAULT_TARGET = "PowerCounter.targetCounterNumber"
    const val COUNTER_MINIMUM_TARGET = "PowerCounter.minimumTarget"
    const val COUNTER_MAXIMUM = "PowerCounter.MAX_VALUE"
    const val COUNTER_RESET_TARGET = "PowerCounter.resetTargetNumber"
    const val TIMER_DEFAULT_SECONDS = "TimerSwitch.timerLength"
    const val TIMER_MINIMUM_SECONDS = "TimerSwitch.minimumTimerLengthSeconds"
    const val TIMER_ADVANCE_SECONDS = "TimerSwitch.advanceTimeSeconds"

    /** A per-item key, `<shortName>.<field>`. */
    fun item(shortName: String, field: String): String = "$shortName.$field"
}
