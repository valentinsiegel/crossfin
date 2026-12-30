package dev.naison.crossfin.ui.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import platform.Foundation.NSCalendar
import platform.Foundation.NSDate
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSLocale
import platform.Foundation.currentLocale
import platform.Foundation.timeIntervalSinceDate

// The hour of the user's region and settings is written with "a" (AM, PM) when it is 12-hour.
@Composable
internal actual fun systemUses24Hour(): Boolean = remember {
    NSDateFormatter.dateFormatFromTemplate("j", 0u, NSLocale.currentLocale)?.contains('a') != true
}

internal actual fun localMillisOfDay(): Long {
    val now = NSDate()
    val midnight = NSCalendar.currentCalendar.startOfDayForDate(now)
    return (now.timeIntervalSinceDate(midnight) * 1000).toLong()
}
