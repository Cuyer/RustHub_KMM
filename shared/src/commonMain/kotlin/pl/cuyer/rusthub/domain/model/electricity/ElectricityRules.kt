package pl.cuyer.rusthub.domain.model.electricity

import androidx.compose.runtime.Immutable

/**
 * Every game number the engine uses, keyed `<GameClass>.<field>` or `<shortName>.<field>`.
 * Each default cites its section of docs/electricity-planner.md; Remote Config's
 * `ELECTRICITY_RULES` corrects them through [withOverrides].
 */
@Immutable
data class ElectricityRules(val params: Map<String, Double>) {

    fun param(key: String): Double =
        params[key] ?: throw IllegalStateException("Missing electricity rule $key")

    /**
     * The rules with [overrides] applied, keeping only values the engine can run with: a known
     * key and a finite value that is not negative. Zero also needs the game's own value to be
     * zero or the key to be in [ZERO_SAFE_KEYS]: elsewhere the engine divides by the value,
     * steps its clock by it or repeats on it, so a zero would stall or break a run.
     */
    fun withOverrides(overrides: Map<String, Double>): ElectricityRules =
        copy(
            params = params + overrides.filter { (key, value) ->
                val gameValue = params[key]
                gameValue != null && value.isFinite() && value >= 0.0 &&
                    (value > 0.0 || gameValue <= 0.0 || key in ZERO_SAFE_KEYS)
            },
        )

    companion object {
        /**
         * Keys an override may set to zero although the game's value is above it: the engine
         * reads each as a flag, a one-off delay, a jitter or a minimum (docs §9.5). Every other
         * key keeps refusing zero, the safe side for a key nobody has checked; a zero history
         * size or fresh-water ratio would break a run.
         */
        private val ZERO_SAFE_KEYS = setOf(
            "water.barrel.autofillOutputs",
            "water.catcher.small.autofillOutputs",
            "water.catcher.large.autofillOutputs",
            "waterpump.autofillOutputs",
            "water.purifier.storage.autofillOutputs",
            "powered.water.purifier.storage.autofillOutputs",
            RuleKeys.ROOT_START_DELAY_SECONDS,
            RuleKeys.LIQUID_TRANSFER_START_SECONDS,
            RuleKeys.SOLAR_SUN_UPDATE_JITTER_SECONDS,
            RuleKeys.CATCHER_COLLECT_INTERVAL_RANDOM,
            RuleKeys.BATTERY_DISCHARGE_MINIMUM_CHARGE,
            RuleKeys.BATTERY_OUTPUT_MINIMUM_CHARGE,
            RuleKeys.SOLAR_DOT_MINIMUM,
            RuleKeys.CONVEYOR_MOVE_RANDOM_FRACTION,
        )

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
                RuleKeys.TIMER_ADVANCE_SECONDS to 0.1,
                // §7.21
                RuleKeys.BUTTON_PRESS_DURATION_SECONDS to 5.0,
                RuleKeys.BUTTON_PRESS_POWER_SECONDS to 0.5,
                RuleKeys.BUTTON_PRESS_POWER_AMOUNT to 2.0,
                // §7.23–§7.26
                RuleKeys.PAD_PRESS_POWER_SECONDS to 0.5,
                RuleKeys.PAD_PRESS_POWER_AMOUNT to 2.0,
                RuleKeys.LASER_CHECK_SECONDS to 1.0,
                RuleKeys.HBHF_RECOUNT_SECONDS to 1.0,
                RuleKeys.HBHF_PLAYERS_ON_TAP to 1.0,
                RuleKeys.SEISMIC_HOLD_SECONDS to 3.0,
                RuleKeys.SEISMIC_LEVEL_ON_TAP to 1.0,
                // §7.27–§7.28
                RuleKeys.RF_MIN_FREQUENCY to 1.0,
                RuleKeys.RF_MAX_FREQUENCY to 999_999.0,
                RuleKeys.RF_BROADCASTER_FREQUENCY to 0.0,
                RuleKeys.RF_RECEIVER_FREQUENCY to 0.0,
                // §7.29–§7.31
                RuleKeys.TARGET_ACTIVATION_POWER_SECONDS to 0.5,
                RuleKeys.TARGET_ACTIVATION_POWER_AMOUNT to 1.0,
                RuleKeys.TARGET_RESET_SECONDS to 6.0,
                RuleKeys.TARGET_RESET_WITH_INPUT_SECONDS to 0.25,
                RuleKeys.TARGET_TOGGLE_COOLDOWN_SECONDS to 1.0,
                RuleKeys.TARGET_TOGGLE_COOLDOWN_WITH_INPUT_SECONDS to 0.25,
                RuleKeys.TARGET_BURST_REFRESH_FACTOR to 1.01,
                RuleKeys.STORAGE_MONITOR_RESET_SECONDS to 0.5,
                RuleKeys.TURRET_STARTUP_SECONDS to 2.0,
                // §7.35
                RuleKeys.LIQUID_AUTOFILL_TICK_RATE to 2.0,
                RuleKeys.LIQUID_AUTOFILL_TICK_AMOUNT to 2.0,
                RuleKeys.LIQUID_MAX_PUSH_TARGETS to 12.0,
                RuleKeys.LIQUID_TRANSFER_START_SECONDS to 10.0,
                RuleKeys.LIQUID_DRAIN_UPDATE_SECONDS to 0.2,
                RuleKeys.LIQUID_RECHECK_SECONDS to 0.1,
                RuleKeys.LIQUID_DEDUCT_FUEL_SECONDS to 1.0,
                RuleKeys.WATER_CONTAINERS_LEAVE_WATER_BEHIND to 0.0,
                "water.barrel.maxStackSize" to 20_000.0,
                "water.barrel.maxOutputFlow" to 12.0,
                "water.barrel.autofillOutputs" to 1.0,
                "hitchtroughcombo.maxStackSize" to 5_000.0,
                "hitchtroughcombo.maxOutputFlow" to 0.0,
                "hitchtroughcombo.autofillOutputs" to 0.0,
                // §7.36
                RuleKeys.CATCHER_COLLECT_INTERVAL to 60.0,
                RuleKeys.CATCHER_COLLECT_INTERVAL_RANDOM to 0.1,
                RuleKeys.CATCHER_BASE_RATE to 0.25,
                RuleKeys.CATCHER_RAIN_RATE to 500.0,
                "water.catcher.small.maxItemToCreate" to 10.0,
                "water.catcher.large.maxItemToCreate" to 30.0,
                "water.catcher.small.maxStackSize" to 10_000.0,
                "water.catcher.large.maxStackSize" to 50_000.0,
                "water.catcher.small.maxOutputFlow" to 6.0,
                "water.catcher.large.maxOutputFlow" to 12.0,
                "water.catcher.small.autofillOutputs" to 1.0,
                "water.catcher.large.autofillOutputs" to 1.0,
                // §7.38
                RuleKeys.FLUID_SWITCH_SEND_CHANGED_RESPONSE_TIMES to 2.0,
                // §7.39
                "waterpump.PumpInterval" to 20.0,
                "waterpump.AmountPerPump" to 170.0,
                "waterpump.maxStackSize" to 2_000.0,
                "waterpump.maxOutputFlow" to 12.0,
                "waterpump.autofillOutputs" to 1.0,
                // §7.40
                RuleKeys.OVEN_UPDATE_RATE to 0.5,
                "water.purifier.waterToProcessPerMinute" to 1_000.0,
                "water.purifier.freshWaterRatio" to 4.0,
                "water.purifier.stopWhenOutputFull" to 0.0,
                "water.purifier.maxStackSize" to 5_000.0,
                "water.purifier.maxOutputFlow" to 12.0,
                "water.purifier.autofillOutputs" to 0.0,
                "water.purifier.storage.maxStackSize" to 2_000.0,
                "water.purifier.storage.maxOutputFlow" to 12.0,
                "water.purifier.storage.autofillOutputs" to 1.0,
                // §7.41
                "powered.water.purifier.ConvertInterval" to 5.0,
                "powered.water.purifier.waterToProcessPerMinute" to 4_000.0,
                "powered.water.purifier.freshWaterRatio" to 2.0,
                "powered.water.purifier.stopWhenOutputFull" to 0.0,
                "powered.water.purifier.maxStackSize" to 5_000.0,
                "powered.water.purifier.maxOutputFlow" to 12.0,
                "powered.water.purifier.autofillOutputs" to 0.0,
                "powered.water.purifier.storage.maxStackSize" to 2_000.0,
                "powered.water.purifier.storage.maxOutputFlow" to 12.0,
                "powered.water.purifier.storage.autofillOutputs" to 1.0,
                // §7.42
                RuleKeys.SPRINKLER_CONSUMPTION_AMOUNT to 2.0,
                "electric.sprinkler.SplashFrequency" to 1.0,
                // §11.1
                RuleKeys.FURNACE_FUEL_SLOTS to 1.0,
                RuleKeys.FURNACE_INPUT_SLOTS to 2.0,
                RuleKeys.FURNACE_OUTPUT_SLOTS to 3.0,
                RuleKeys.LARGE_FURNACE_FUEL_SLOTS to 2.0,
                RuleKeys.LARGE_FURNACE_INPUT_SLOTS to 5.0,
                RuleKeys.LARGE_FURNACE_OUTPUT_SLOTS to 10.0,
                // §11.3
                RuleKeys.CONTAINER_SOURCE_DEPTH to 32.0,
                RuleKeys.CONTAINER_SOURCE_MAX_FOUND to 32.0,
                RuleKeys.CONTAINER_SOURCE_MAX_PER_STORAGE to 2.0,
                // §11.4
                RuleKeys.CONVEYOR_MAX_STACK_SIZE_PER_MOVE to 128.0,
                RuleKeys.CONVEYOR_MAX_FILTER_SIZE to 30.0,
                RuleKeys.CONVEYOR_FILTERS_MAX_READ to 60.0,
                RuleKeys.CONVEYOR_MOVE_FREQUENCY to 5.0,
                RuleKeys.CONVEYOR_MOVE_RANDOM_FRACTION to 0.5,
                RuleKeys.CONVEYOR_MAX_STACKS_PER_TICK to 12.0,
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
    const val TIMER_ADVANCE_SECONDS = "TimerSwitch.advanceTimeSeconds"
    const val BUTTON_PRESS_DURATION_SECONDS = "PressButton.pressDuration"
    const val BUTTON_PRESS_POWER_SECONDS = "PressButton.pressPowerTime"
    const val BUTTON_PRESS_POWER_AMOUNT = "PressButton.pressPowerAmount"
    const val PAD_PRESS_POWER_SECONDS = "PressurePad.pressPowerTime"
    const val PAD_PRESS_POWER_AMOUNT = "PressurePad.pressPowerAmount"
    const val LASER_CHECK_SECONDS = "LaserDetector.visibilityCheckSeconds"
    const val HBHF_RECOUNT_SECONDS = "HBHFSensor.updatePassthroughAmountSeconds"
    const val HBHF_PLAYERS_ON_TAP = "HBHFSensor.playersOnTap"
    const val SEISMIC_HOLD_SECONDS = "SeismicSensor.holdTime"
    const val SEISMIC_LEVEL_ON_TAP = "SeismicSensor.vibrationLevelOnTap"
    const val RF_MIN_FREQUENCY = "RFManager.minFreq"
    const val RF_MAX_FREQUENCY = "RFManager.maxFreq"
    const val RF_BROADCASTER_FREQUENCY = "RFBroadcaster.frequency"
    const val RF_RECEIVER_FREQUENCY = "RFReceiver.frequency"
    const val TARGET_ACTIVATION_POWER_SECONDS = "ReactiveTarget.activationPowerTime"
    const val TARGET_ACTIVATION_POWER_AMOUNT = "ReactiveTarget.activationPowerAmount"
    const val TARGET_RESET_SECONDS = "ReactiveTarget.queueResetSeconds"
    const val TARGET_RESET_WITH_INPUT_SECONDS = "ReactiveTarget.queueResetWithInputSeconds"
    const val TARGET_TOGGLE_COOLDOWN_SECONDS = "ReactiveTarget.toggleCooldownSeconds"
    const val TARGET_TOGGLE_COOLDOWN_WITH_INPUT_SECONDS =
        "ReactiveTarget.toggleCooldownWithInputSeconds"
    const val TARGET_BURST_REFRESH_FACTOR = "ReactiveTarget.burstRefreshFactor"
    const val STORAGE_MONITOR_RESET_SECONDS = "StorageMonitor.resetSwitchSeconds"
    const val TURRET_STARTUP_SECONDS = "AutoTurret.startupSeconds"
    const val LIQUID_AUTOFILL_TICK_RATE = "LiquidContainer.autofillTickRate"
    const val LIQUID_AUTOFILL_TICK_AMOUNT = "LiquidContainer.autofillTickAmount"
    const val LIQUID_MAX_PUSH_TARGETS = "LiquidContainer.maxPushTargets"
    const val LIQUID_TRANSFER_START_SECONDS = "LiquidContainer.waterTransferStartTime"
    const val LIQUID_DRAIN_UPDATE_SECONDS = "LiquidContainer.drainUpdateSeconds"
    const val LIQUID_RECHECK_SECONDS = "LiquidContainer.recheckSeconds"
    const val LIQUID_DEDUCT_FUEL_SECONDS = "LiquidContainer.deductFuelSeconds"
    const val WATER_CONTAINERS_LEAVE_WATER_BEHIND = "Server.waterContainersLeaveWaterBehind"
    const val CATCHER_COLLECT_INTERVAL = "WaterCatcher.collectInterval"
    const val CATCHER_COLLECT_INTERVAL_RANDOM = "WaterCatcher.collectIntervalRandom"
    const val CATCHER_BASE_RATE = "WaterCatcherCollectRate.baseRate"
    const val CATCHER_RAIN_RATE = "WaterCatcherCollectRate.rainRate"
    const val FLUID_SWITCH_SEND_CHANGED_RESPONSE_TIMES = "FluidSwitch.sendChangedResponseTimes"
    const val OVEN_UPDATE_RATE = "BaseOven.UpdateRate"
    const val SPRINKLER_CONSUMPTION_AMOUNT = "Sprinkler.ConsumptionAmount"
    const val FURNACE_FUEL_SLOTS = "furnace.fuelSlots"
    const val FURNACE_INPUT_SLOTS = "furnace.inputSlots"
    const val FURNACE_OUTPUT_SLOTS = "furnace.outputSlots"
    const val LARGE_FURNACE_FUEL_SLOTS = "furnace.large.fuelSlots"
    const val LARGE_FURNACE_INPUT_SLOTS = "furnace.large.inputSlots"
    const val LARGE_FURNACE_OUTPUT_SLOTS = "furnace.large.outputSlots"
    const val CONTAINER_SOURCE_DEPTH = "IndustrialConveyor.MaxContainerDepth"
    const val CONTAINER_SOURCE_MAX_FOUND = "IOEntity.containerSourceMaxFound"
    const val CONTAINER_SOURCE_MAX_PER_STORAGE = "IOEntity.containerSourceMaxPerStorage"
    const val CONVEYOR_MAX_STACK_SIZE_PER_MOVE = "IndustrialConveyor.MaxStackSizePerMove"
    const val CONVEYOR_MAX_FILTER_SIZE = "IndustrialConveyor.MAX_FILTER_SIZE"
    const val CONVEYOR_FILTERS_MAX_READ = "IndustrialConveyor.changeFiltersMaxRead"
    const val CONVEYOR_MOVE_FREQUENCY = "Server.conveyorMoveFrequency"
    const val CONVEYOR_MOVE_RANDOM_FRACTION = "IndustrialConveyor.moveRandomFraction"
    const val CONVEYOR_MAX_STACKS_PER_TICK = "Server.maxItemStacksMovedPerTickIndustrial"

    /** A per-item key, `<shortName>.<field>`. */
    fun item(shortName: String, field: String): String = "$shortName.$field"
}
