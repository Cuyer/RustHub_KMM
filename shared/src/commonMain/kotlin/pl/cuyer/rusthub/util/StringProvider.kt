package pl.cuyer.rusthub.util

import dev.icerock.moko.resources.PluralsResource
import dev.icerock.moko.resources.StringResource

expect class StringProvider {
    fun get(res: StringResource, vararg args: Any): String

    /**
     * A plural in the form for [quantity] - "1 minute ago" against "2 minutes ago", and the
     * few/many forms the Slavic locales need - formatted with [args].
     */
    fun getPlural(res: PluralsResource, quantity: Int, vararg args: Any): String
}

/** [res] in the form for [count], with the count as its one argument: "1 minute ago". */
fun StringProvider.plural(res: PluralsResource, count: Long): String =
    getPlural(res, count.coerceIn(0L, Int.MAX_VALUE.toLong()).toInt(), count)
