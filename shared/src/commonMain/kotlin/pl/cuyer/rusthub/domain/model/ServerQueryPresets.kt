package pl.cuyer.rusthub.domain.model

/**
 * Expands client-side filter presets into a query the API understands.
 *
 * [ServerFilter.WIPING_SOON] is a UI shortcut, not a backend list: it means
 * "everything, soonest wipe first". Resolving it here rather than in
 * `FilterUi.toDomain` keeps it out of persistence — writing the preset's sort
 * into the stored filter would overwrite whatever order the user picked in the
 * filter sheet, and it would survive after they left the preset.
 *
 * Apply this once, before deriving the cache key, so the key reflects what was
 * actually requested.
 */
fun ServerQuery.resolvePresets(): ServerQuery =
    if (filter == ServerFilter.WIPING_SOON) {
        copy(order = Order.NEXT_WIPE, filter = ServerFilter.ALL)
    } else {
        this
    }
