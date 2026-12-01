package dev.kevin.kevboulon.data.time

import dev.kevin.kevboulon.domain.repository.Calendar
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

/** Jour courant du téléphone, dans son fuseau horaire. */
class SystemCalendar : Calendar {
    @OptIn(ExperimentalTime::class)
    override fun today(): Long =
        Clock.System
            .todayIn(TimeZone.currentSystemDefault())
            .toEpochDays()
}
