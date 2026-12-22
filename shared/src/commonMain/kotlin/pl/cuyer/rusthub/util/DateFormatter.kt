package pl.cuyer.rusthub.util

import kotlinx.datetime.LocalDateTime

expect fun formatLocalDateTime(dateTime: LocalDateTime): String

/** The time half of [formatLocalDateTime]. */
expect fun formatLocalTime(dateTime: LocalDateTime): String
