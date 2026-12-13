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
}
