package pl.cuyer.rusthub.data.electricity.engine

import pl.cuyer.rusthub.domain.model.electricity.ElectricityRules
import pl.cuyer.rusthub.domain.model.electricity.RuleKeys
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor

/**
 * The planner's day (docs/electricity-planner.md §4.1): day hours and night hours each pass at
 * their own constant rate. Times are game seconds since the simulation's start; hours are
 * in-game clock hours.
 */
class GameClock(rules: ElectricityRules, val startHour: Double) {
    private val sunrise = rules.param(RuleKeys.SUNRISE_HOUR)
    private val dayHours = rules.param(RuleKeys.SUNSET_HOUR) - sunrise
    private val daySeconds = rules.param(RuleKeys.DAY_SECONDS)
    private val secondsPerDayHour = daySeconds / dayHours
    private val secondsPerNightHour =
        rules.param(RuleKeys.NIGHT_SECONDS) / (HOURS_PER_DAY - dayHours)

    /** One in-game day, in game seconds. */
    val cycleSeconds: Double = daySeconds + rules.param(RuleKeys.NIGHT_SECONDS)

    /** Game seconds from the last sunrise before the start to the start. */
    private val startPhase = secondsAfterSunrise((startHour - sunrise).mod(HOURS_PER_DAY))
    private val startHours = hoursFromSunrise(startPhase)

    /** The clock hour, in [0, 24). */
    fun hourOfDay(gameSeconds: Double): Double =
        (sunrise + hoursFromSunrise(startPhase + gameSeconds)).mod(HOURS_PER_DAY)

    fun isNight(gameSeconds: Double): Boolean =
        (startPhase + gameSeconds).mod(cycleSeconds) >= daySeconds

    /** How many game seconds the current in-game hour lasts: what 1 h/s plays per second. */
    fun gameSecondsPerHourAt(gameSeconds: Double): Double =
        if (isNight(gameSeconds)) secondsPerNightHour else secondsPerDayHour

    /**
     * The dot product of the sun's direction with a panel facing the noon sun (§4.2): the sun
     * crosses a half circle from sunrise to sunset. Meaningful by day only.
     */
    fun sunDot(gameSeconds: Double): Double {
        val noon = sunrise + dayHours / 2
        return cos(PI * abs(hourOfDay(gameSeconds) - noon) / dayHours)
    }

    /** In-game hours passed since the start, counting whole days. */
    fun elapsedHours(gameSeconds: Double): Double =
        hoursFromSunrise(startPhase + gameSeconds) - startHours

    /** The game seconds at which [hours] in-game hours have passed since the start. */
    fun gameSecondsAfterHours(hours: Double): Double {
        val target = startHours + hours
        val days = floor(target / HOURS_PER_DAY)
        return days * cycleSeconds + secondsAfterSunrise(target - days * HOURS_PER_DAY) -
            startPhase
    }

    /** Hours since a sunrise, counting whole days, for game seconds since that sunrise. */
    private fun hoursFromSunrise(seconds: Double): Double {
        val days = floor(seconds / cycleSeconds)
        val rest = seconds - days * cycleSeconds
        val hours = if (rest < daySeconds) {
            rest / secondsPerDayHour
        } else {
            dayHours + (rest - daySeconds) / secondsPerNightHour
        }
        return days * HOURS_PER_DAY + hours
    }

    /** Game seconds since a sunrise for [hours] in [0, 24) since it. */
    private fun secondsAfterSunrise(hours: Double): Double = if (hours < dayHours) {
        hours * secondsPerDayHour
    } else {
        daySeconds + (hours - dayHours) * secondsPerNightHour
    }

    private companion object {
        const val HOURS_PER_DAY = 24.0
    }
}
