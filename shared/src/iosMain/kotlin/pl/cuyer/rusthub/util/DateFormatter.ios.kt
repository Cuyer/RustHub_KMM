package pl.cuyer.rusthub.util

import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toNSDate
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSDateFormatterMediumStyle
import platform.Foundation.NSDateFormatterNoStyle
import platform.Foundation.NSDateFormatterShortStyle
import platform.Foundation.NSDateFormatterStyle
import platform.Foundation.NSLocale
import platform.Foundation.currentLocale
import kotlin.time.ExperimentalTime

actual fun formatLocalDateTime(dateTime: LocalDateTime): String =
    format(dateTime, dateStyle = NSDateFormatterMediumStyle)

actual fun formatLocalTime(dateTime: LocalDateTime): String =
    format(dateTime, dateStyle = NSDateFormatterNoStyle)

@OptIn(ExperimentalTime::class)
private fun format(dateTime: LocalDateTime, dateStyle: NSDateFormatterStyle): String {
    val formatter = NSDateFormatter()
    formatter.dateStyle = dateStyle
    formatter.timeStyle = NSDateFormatterShortStyle
    formatter.locale = NSLocale.currentLocale
    val instant = dateTime.toInstant(TimeZone.currentSystemDefault())
    val nsDate = instant.toNSDate()
    return formatter.stringFromDate(nsDate)
}