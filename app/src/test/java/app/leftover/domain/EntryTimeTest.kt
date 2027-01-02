package app.leftover.domain

import app.leftover.data.db.TransactionEntity
import app.leftover.data.db.TxSource
import app.leftover.data.db.TxType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class EntryTimeTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val today = LocalDate.of(2027, 1, 2)
    private val now = today.atTime(15, 20, 30)
    private fun ms(at: LocalDateTime) = at.atZone(zone).toInstant().toEpochMilli()

    @Test fun noTimePickedIsNow() = assertEquals(ms(now), EntryTime.moment(today, null, now, zone))
    @Test fun anEarlierDayKeepsTheTimePicked() = assertEquals(ms(today.minusDays(1).atTime(21, 5)), EntryTime.moment(today.minusDays(1), LocalTime.of(21, 5), now, zone))
    @Test fun aTimeStillToComeTodayIsNow() = assertEquals(ms(now), EntryTime.moment(today, LocalTime.of(21, 5), now, zone))

    @Test fun theSameMinuteKeepsTheExactMoment() {
        val was = ms(today.atTime(9, 14, 37))
        assertEquals(was, EntryTime.moved(was, today, LocalTime.of(9, 14), now, zone))
        assertEquals(ms(today.minusDays(3).atTime(9, 14, 37)), EntryTime.moved(was, today.minusDays(3), LocalTime.of(9, 14), now, zone))
        assertEquals(ms(today.atTime(9, 15)), EntryTime.moved(was, today, LocalTime.of(9, 15), now, zone))
    }

    @Test fun twelveHourClockGoesBothWays() {
        for (h in 0..23) { val (twelve, pm) = EntryTime.twelve(h); assertEquals(LocalTime.of(h, 7), EntryTime.of(twelve, 7, pm)) }
        assertEquals(12 to false, EntryTime.twelve(0)); assertEquals(12 to true, EntryTime.twelve(12))
    }

    @Test fun anImportedDayHasNoTime() {
        fun tx(source: TxSource, at: LocalTime) = TransactionEntity(type = TxType.EXPENSE, amount = 100, accountId = 1, occurredAt = ms(today.atTime(at)), source = source)
        assertFalse(EntryTime.known(tx(TxSource.IMPORT, LocalTime.NOON), zone))
        assertTrue(EntryTime.known(tx(TxSource.IMPORT, LocalTime.of(12, 1)), zone))
        assertTrue(EntryTime.known(tx(TxSource.MANUAL, LocalTime.NOON), zone))
    }

    @Test fun aNewNameIsTidyAndItsOwn() {
        assertEquals(Rename.Result.Ok("HDFC Regalia"), Rename.check("  HDFC   Regalia ", 30, listOf("ICICI")))
        assertEquals(Rename.Result.Invalid("Give it a name"), Rename.check("   ", 30))
        assertEquals(Rename.Result.Invalid("You already have one called Cash"), Rename.check("cash", 30, listOf("Cash")))
    }
}
