package app.leftover.domain

import app.leftover.data.db.TransactionEntity
import app.leftover.data.db.TxSource
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** When something happened, to the minute: the day and time a form holds, and the moment they come to. */
object EntryTime {
    fun timeOf(at: Long, zone: ZoneId = ZoneId.systemDefault()): LocalTime = Instant.ofEpochMilli(at).atZone(zone).toLocalTime()

    /**
     * The moment for [day] at [time], or at the time it is now when no time was picked. Something that has happened can't
     * be later than [now], so a time still to come today counts as now.
     */
    fun moment(day: LocalDate, time: LocalTime?, now: LocalDateTime, zone: ZoneId = ZoneId.systemDefault()): Long =
        minOf(day.atTime(time ?: now.toLocalTime()), maxOf(now, day.atStartOfDay())).atZone(zone).toInstant().toEpochMilli()

    /** [was] moved to [day] and [time]. Left on the same minute it keeps the exact moment it had. */
    fun moved(was: Long, day: LocalDate, time: LocalTime, now: LocalDateTime, zone: ZoneId = ZoneId.systemDefault()): Long {
        val old = Instant.ofEpochMilli(was).atZone(zone).toLocalDateTime()
        val same = time.hour == old.hour && time.minute == old.minute
        if (same && day == old.toLocalDate()) return was
        return moment(day, if (same) old.toLocalTime() else time, now, zone)
    }

    /** Whether [time] on [day] is still to come. */
    fun ahead(day: LocalDate, time: LocalTime, now: LocalDateTime): Boolean = day.atTime(time).isAfter(now)

    /** Whether its time is a real one. A file that only gave the day puts its entries at exactly noon. */
    fun known(tx: TransactionEntity, zone: ZoneId = ZoneId.systemDefault()): Boolean = tx.source != TxSource.IMPORT || timeOf(tx.occurredAt, zone) != LocalTime.NOON

    /** The hour and half of the day a 12-hour clock shows: 0 is 12 am, 13 is 1 pm. */
    fun twelve(hour: Int): Pair<Int, Boolean> = (if (hour % 12 == 0) 12 else hour % 12) to (hour >= 12)

    fun of(twelve: Int, minute: Int, pm: Boolean): LocalTime = LocalTime.of(twelve % 12 + if (pm) 12 else 0, minute)
}
