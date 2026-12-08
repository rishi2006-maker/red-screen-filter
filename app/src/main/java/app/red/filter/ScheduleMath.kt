package app.red.filter

import java.time.LocalTime
import java.time.ZonedDateTime

/** Pure schedule logic (no Android dependencies, unit-tested). */
object ScheduleMath {

    const val MINUTES_PER_DAY = 24 * 60

    /**
     * Whether [minuteOfDay] falls inside the daily window [start, end).
     * Windows where start > end cross midnight (e.g. 21:00 → 07:00).
     * A window where start == end is treated as empty.
     */
    fun isActive(minuteOfDay: Int, start: Int, end: Int): Boolean = when {
        start == end -> false
        start < end -> minuteOfDay in start until end
        else -> minuteOfDay >= start || minuteOfDay < end
    }

    fun minuteOfDay(time: LocalTime): Int = time.hour * 60 + time.minute

    /**
     * The next moment strictly after [now] at which the wall clock reads [minuteOfDay].
     * Uses the zone rules of [now], so daylight-saving changes are handled.
     */
    fun nextOccurrence(minuteOfDay: Int, now: ZonedDateTime): ZonedDateTime {
        val time = LocalTime.of(minuteOfDay / 60, minuteOfDay % 60)
        val today = ZonedDateTime.of(now.toLocalDate(), time, now.zone)
        return if (today.isAfter(now)) {
            today
        } else {
            ZonedDateTime.of(now.toLocalDate().plusDays(1), time, now.zone)
        }
    }
}
