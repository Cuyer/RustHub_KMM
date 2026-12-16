package pl.cuyer.rusthub.ui.feature.electricity.editor

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import pl.cuyer.rusthub.domain.model.electricity.ElementReading
import pl.cuyer.rusthub.domain.model.electricity.IoKind
import pl.cuyer.rusthub.domain.model.electricity.IoPort
import pl.cuyer.rusthub.domain.model.electricity.PlacedElement
import pl.cuyer.rusthub.domain.model.electricity.PortDirection
import pl.cuyer.rusthub.presentation.features.electricity.editor.ElementSettingsSpec
import pl.cuyer.rusthub.presentation.features.electricity.editor.SettingKind

/**
 * What a socket does for its part: carries power or water, commands the part (a trigger), or
 * reports its state (a status). The catalog has no such field, so triggers and statuses are
 * the socket names the engine doc's inventory treats so (doc §2, §10.4).
 */
enum class PortRole { POWER, WATER, TRIGGER, STATUS }

fun portRole(port: IoPort): PortRole = when {
    port.kind == IoKind.FLUID -> PortRole.WATER
    port.direction == PortDirection.INPUT && port.name in triggerInputs -> PortRole.TRIGGER
    port.direction == PortDirection.OUTPUT && port.name in statusOutputs -> PortRole.STATUS
    else -> PortRole.POWER
}

private val triggerInputs = setOf(
    "Switch On", "Switch Off", "Toggle", "Toggle On", "Toggle Play", "Turn On", "Turn Off",
    "Set", "Reset", "Reset Counter", "Increment Counter", "Decrement Counter", "Open", "Close",
    "Lower", "Call Elevator", "Force Start", "Force Stop", "Invert Mode", "Block Passthrough",
    "Frame 1", "Frame 2", "Frame 3", "Frame 4", "Frame 5",
)

private val statusOutputs = setOf(
    "Fully Charged", "Has Target", "Low Ammo", "No Ammo", "Needs Stirring", "Call Passthrough",
)

/**
 * Whether a part with its own on/off switch (its sheet offers "Switched on") is on: the
 * engine's reading, else its start setting. Null for a part without one.
 */
fun switchLight(element: PlacedElement, reading: ElementReading?): Boolean? {
    if (SettingKind.SWITCHED_ON !in ElementSettingsSpec.kinds(element.shortName)) return null
    return reading?.on ?: element.settings.switchedOn
}

enum class GlowTint { WARM, COOL, RED, GREEN, BLUE, AMBER, NEON }

/** How a lamp glows: its colour, and whether it blinks (warning lamps). */
@Immutable
data class LampGlow(val tint: GlowTint, val blinks: Boolean)

/** Whether a glow round [center] reaches [rect]: it spreads past its node, so it culls apart. */
fun isGlowVisible(center: Offset, rect: Rect): Boolean =
    Rect(center, BoardPalette.GLOW_RADIUS).overlaps(rect)

/** The glow of a lamp that has power and receives some; null for no glow now. */
fun lampGlow(shortName: String, reading: ElementReading?): LampGlow? {
    val glow = lamps[shortName] ?: return null
    return glow.takeIf { reading != null && reading.powered && reading.input > 0 }
}

private val lamps: Map<String, LampGlow> = buildMap {
    fun steady(tint: GlowTint, vararg names: String) =
        names.forEach { put(it, LampGlow(tint, blinks = false)) }
    fun blinking(tint: GlowTint, vararg names: String) =
        names.forEach { put(it, LampGlow(tint, blinks = true)) }
    steady(
        GlowTint.WARM,
        "ceilinglight", "electric.bulbstringlights", "electric.chandelier", "electric.fairylights",
        "electric.simplelight", "electric.spotlight", "electric.spotlight.tripod",
        "electric.tablelight", "industrial.wall.light", "searchlight", "soundlight",
        "laserlight", "xmas.lightstring.advanced",
    )
    steady(GlowTint.COOL, "electric.fluorescentlight", "electric.fluorescentlight.ceiling")
    steady(GlowTint.RED, "industrial.wall.light.red")
    steady(GlowTint.GREEN, "industrial.wall.light.green")
    steady(GlowTint.BLUE, "industrial.wall.light.blue")
    steady(
        GlowTint.NEON,
        "sign.neon.125x125", "sign.neon.125x215", "sign.neon.125x215.animated",
        "sign.neon.xl", "sign.neon.xl.animated", "neonsigntr",
    )
    blinking(GlowTint.AMBER, "electric.flasherlight")
    blinking(GlowTint.RED, "electric.sirenlight")
    blinking(GlowTint.COOL, "strobelight")
}
