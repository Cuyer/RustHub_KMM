package pl.cuyer.rusthub.data.electricity.engine

import pl.cuyer.rusthub.data.electricity.COPY_RIG_FPS
import pl.cuyer.rusthub.data.electricity.copyRig
import pl.cuyer.rusthub.data.electricity.copyRigActions
import pl.cuyer.rusthub.data.electricity.copyRigItems
import pl.cuyer.rusthub.data.electricity.copyRigSim
import pl.cuyer.rusthub.data.electricity.hundredElementsPlan
import pl.cuyer.rusthub.data.electricity.industrialCopyRig
import pl.cuyer.rusthub.data.electricity.radioAndPurifierRig
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import java.lang.reflect.Field
import java.lang.reflect.Modifier
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Right after [Simulation.copy], every field of the copy and of each of its parts must hold what
 * the live run's does, with each part it refers to replaced by that part's copy. A behaviour
 * test only sees state that changes what a rig does next; this sees all of it, so a field that
 * `copyStateFrom` misses fails here whatever plan would show it.
 */
class SimulationCopyFieldsTest {

    @Test
    fun `a copy holds every field of the live run, for every part`() {
        assertTrue(copyRigItems.size > 80)
        for (item in copyRigItems) assertCopiesHoldEveryField(copyRig(item), item.shortName)
    }

    @Test
    fun `a copy holds every field of the live run, with industrial parts`() {
        assertCopiesHoldEveryField(industrialCopyRig(), "industrial")
    }

    @Test
    fun `a copy holds every field of the live run, with radio and a purifier`() {
        assertCopiesHoldEveryField(radioAndPurifierRig(), "radio and purifier")
    }

    @Test
    fun `a copy of the performance plan holds every field, five cycles in`() {
        val live = simOf(hundredElementsPlan())
        live.advanceSeconds(5 * live.clock.cycleSeconds + 17.3)
        assertSameState(live, live.copy(), "performance plan")
    }

    /**
     * Copies [plan]'s live run every quarter second for its first 20 s, and every 7 frames for
     * 3 s after each of its first actions, while presses, boots and knock-downs are under way.
     */
    private fun assertCopiesHoldEveryField(plan: ElectricityPlan, name: String) {
        val live = copyRigSim(plan)
        val early = copyRigActions.filter { it.first <= 2400L * COPY_RIG_FPS }
        val copyAt = buildList {
            addAll(15L..20L * COPY_RIG_FPS step 15)
            for ((frame, _) in early) addAll(frame + 1..frame + 3 * COPY_RIG_FPS step 7)
        }
        val points = (copyAt + early.map { it.first }).distinct().sorted()
        for (point in points) {
            if (point > live.frame) live.advanceFrames(point - live.frame)
            early.filter { it.first == point }.forEach { live.act(it.second) }
            if (point in copyAt) assertSameState(live, live.copy(), "$name at frame $point")
        }
    }

    private fun assertSameState(live: Simulation, copy: Simulation, at: String) {
        val liveParts = live.field<List<IoEntity>>("parts")
        val copyParts = copy.field<List<IoEntity>>("parts")
        if (liveParts.size != copyParts.size) {
            fail("$at: ${liveParts.size} parts, the copy ${copyParts.size}")
        }
        val twins = Twins(live, copy, liveParts.zip(copyParts).toMap())
        twins.sameFields(live, copy, Simulation::class.java, "$at: Simulation", SIMULATION_LOGS)
        liveParts.forEachIndexed { index, part ->
            twins.sameFields(part, copyParts[index], IoEntity::class.java, "$at: ${part.id}")
        }
    }

    private class Twins(
        val live: Simulation,
        val copy: Simulation,
        val parts: Map<IoEntity, IoEntity>,
    ) {

        /** Every field of [a] and [b] declared in their class and its supers up to [upTo]. */
        fun sameFields(
            a: Any,
            b: Any,
            upTo: Class<*>,
            path: String,
            skip: Set<String> = emptySet(),
        ) {
            if (a.javaClass != b.javaClass) fail("$path: ${a.javaClass} vs ${b.javaClass}")
            var type: Class<*>? = a.javaClass
            while (type != null) {
                for (field in type.declaredFields) {
                    if (Modifier.isStatic(field.modifiers) || field.name in skip) continue
                    field.isAccessible = true
                    same(field.get(a), field.get(b), "$path.${field.name}")
                }
                if (type == upTo) break
                type = type.superclass
            }
        }

        fun same(a: Any?, b: Any?, path: String) {
            when {
                a == null || b == null -> if (a != b) fail("$path: $a vs $b")
                a is IoEntity -> if (b !== parts[a]) fail("$path: not the copy of ${a.id}")
                a === live -> if (b !== copy) fail("$path: not the copied simulation")
                a is Lazy<*> || a is Function<*> -> Unit
                a is Number || a is Boolean || a is String || a is Char || a is Enum<*> ->
                    if (a != b) fail("$path: $a vs $b")
                a is IntArray -> if (!a.contentEquals(b as IntArray)) fail("$path: arrays differ")
                a is DoubleArray ->
                    if (!a.contentEquals(b as DoubleArray)) fail("$path: arrays differ")
                a is Array<*> -> {
                    b as Array<*>
                    if (a.size != b.size) fail("$path: size ${a.size} vs ${b.size}")
                    a.indices.forEach { same(a[it], b[it], "$path[$it]") }
                }
                a is java.util.HashMap<*, *> && a !is java.util.LinkedHashMap<*, *> ->
                    sameUnordered(a, b as Map<*, *>, path)
                a is Map<*, *> -> {
                    b as Map<*, *>
                    if (a.size != b.size) fail("$path: size ${a.size} vs ${b.size}")
                    a.entries.zip(b.entries).forEachIndexed { i, (x, y) ->
                        same(x.key, y.key, "$path{$i}.key")
                        same(x.value, y.value, "$path{$i}.value")
                    }
                }
                a is Iterable<*> -> {
                    val x = a.toList()
                    val y = (b as Iterable<*>).toList()
                    if (x.size != y.size) fail("$path: size ${x.size} vs ${y.size}")
                    x.indices.forEach { same(x[it], y[it], "$path[$it]") }
                }
                a.javaClass.name.startsWith(ENGINE_PACKAGE) ->
                    sameFields(a, b, a.javaClass.topEngineClass(), path)
                else -> if (a != b) fail("$path: $a vs $b")
            }
        }

        /** A hash map's order follows identity hashes, which differ between runs. */
        private fun sameUnordered(a: Map<*, *>, b: Map<*, *>, path: String) {
            if (a.size != b.size) fail("$path: size ${a.size} vs ${b.size}")
            for ((key, value) in a) {
                val twinKey = if (key is IoEntity) parts[key] else key
                if (!b.containsKey(twinKey)) fail("$path: no entry for $key")
                same(value, b[twinKey], "$path[$key]")
            }
        }

        private fun Class<*>.topEngineClass(): Class<*> {
            var type: Class<*> = this
            while (type.superclass?.name?.startsWith(ENGINE_PACKAGE) == true) type = type.superclass
            return type
        }
    }

    private companion object {
        const val ENGINE_PACKAGE = "pl.cuyer.rusthub.data.electricity"

        /** A copy starts its logs empty by design. */
        val SIMULATION_LOGS = setOf("actionLog", "eventLog", "sampleLog", "transferLog")

        @Suppress("UNCHECKED_CAST")
        fun <T> Any.field(name: String): T {
            val field: Field = javaClass.getDeclaredField(name)
            field.isAccessible = true
            return field.get(this) as T
        }
    }
}
