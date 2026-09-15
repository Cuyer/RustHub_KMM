package pl.cuyer.rusthub.work

import platform.Foundation.NSUserDefaults
import pl.cuyer.rusthub.data.sync.background.BackgroundWorkEntry

/**
 * The queue on disk, so work queued before the process died is still owed at
 * the next launch - what WorkManager's own database is on Android. Three
 * integer defaults per kind under `rusthub.work.<KIND>.`, absent when unset.
 */
class IosBackgroundWorkStore(
    private val defaults: NSUserDefaults = NSUserDefaults.standardUserDefaults,
) {
    fun read(kind: IosBackgroundWorkKind): BackgroundWorkEntry = BackgroundWorkEntry(
        oneTimeDueAt = readLong(key(kind, ONE_TIME_DUE_AT)),
        periodicDueAt = readLong(key(kind, PERIODIC_DUE_AT)),
        attempts = readLong(key(kind, ATTEMPTS))?.toInt() ?: 0,
    )

    fun write(kind: IosBackgroundWorkKind, entry: BackgroundWorkEntry) {
        writeLong(key(kind, ONE_TIME_DUE_AT), entry.oneTimeDueAt)
        writeLong(key(kind, PERIODIC_DUE_AT), entry.periodicDueAt)
        writeLong(key(kind, ATTEMPTS), entry.attempts.takeIf { it > 0 }?.toLong())
    }

    private fun readLong(key: String): Long? =
        if (defaults.objectForKey(key) == null) null else defaults.integerForKey(key)

    private fun writeLong(key: String, value: Long?) {
        if (value == null) defaults.removeObjectForKey(key) else defaults.setInteger(value, key)
    }

    private fun key(kind: IosBackgroundWorkKind, field: String): String =
        "rusthub.work.${kind.name}.$field"

    private companion object {
        const val ONE_TIME_DUE_AT = "oneTimeDueAt"
        const val PERIODIC_DUE_AT = "periodicDueAt"
        const val ATTEMPTS = "attempts"
    }
}
