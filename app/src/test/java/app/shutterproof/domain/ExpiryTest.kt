package app.shutterproof.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

class ExpiryTest {
    private val berlin = ZoneId.of("Europe/Berlin")

    private fun at(localDateTime: String, zone: ZoneId = berlin): Instant =
        LocalDateTime.parse(localDateTime).atZone(zone).toInstant()

    private fun endOfDay(takenAt: Instant, zone: ZoneId = berlin, dayStartHour: Int = 4): Instant? =
        Expiry.expiresAt(ExpiryRule.END_OF_DAY, takenAt, zone, dayStartHour)

    @Test
    fun untilClearedNeverExpires() {
        assertNull(Expiry.expiresAt(ExpiryRule.UNTIL_CLEARED, at("2026-06-10T09:00"), berlin, 4))
    }

    @Test
    fun morningCheckExpiresWhenTheNextDayStarts() {
        assertEquals(at("2026-06-11T04:00"), endOfDay(at("2026-06-10T09:00")))
    }

    @Test
    fun bedtimeCheckLastsAtLeastTwelveHours() {
        // 04:00 is only 4.5 hours away, so the check is kept until 11:30 the next morning.
        assertEquals(at("2026-06-11T11:30"), endOfDay(at("2026-06-10T23:30")))
    }

    @Test
    fun checkBetweenMidnightAndDayStartLastsTwelveHours() {
        assertEquals(at("2026-06-11T13:00"), endOfDay(at("2026-06-11T01:00")))
    }

    @Test
    fun exactlyTwelveHoursBeforeDayStartExpiresAtDayStart() {
        assertEquals(at("2026-06-11T04:00"), endOfDay(at("2026-06-10T16:00")))
    }

    @Test
    fun nextDayStartIsStrictlyAfterTheGivenTime() {
        assertEquals(at("2026-06-11T04:00"), Expiry.nextDayStart(at("2026-06-10T04:00"), berlin, 4))
        assertEquals(at("2026-06-10T04:00"), Expiry.nextDayStart(at("2026-06-10T03:59"), berlin, 4))
    }

    @Test
    fun dayCanStartAtMidnight() {
        assertEquals(at("2026-06-11T00:00"), Expiry.nextDayStart(at("2026-06-10T18:00"), berlin, 0))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsHoursOutsideTheDay() {
        Expiry.nextDayStart(at("2026-06-10T18:00"), berlin, 24)
    }

    @Test
    fun springForwardGapMovesTheDayStartToTheFirstRealTime() {
        // On 29 March 2026 Berlin clocks jump from 02:00 straight to 03:00 (01:00 UTC).
        assertEquals(
            Instant.parse("2026-03-29T01:00:00Z"),
            Expiry.nextDayStart(at("2026-03-28T12:00"), berlin, 2),
        )
    }

    @Test
    fun fallBackAddsAnHourToTheProofLifetime() {
        // On 25 October 2026 Berlin clocks go back from 03:00 to 02:00, so 08:00 to 04:00
        // the next day is 21 real hours, not 20.
        val takenAt = at("2026-10-24T08:00")
        val expiresAt = endOfDay(takenAt)!!
        assertEquals(Instant.parse("2026-10-25T03:00:00Z"), expiresAt)
        assertEquals(Duration.ofHours(21), Duration.between(takenAt, expiresAt))
    }

    @Test
    fun usesTheCurrentTimeZone() {
        val tokyo = ZoneId.of("Asia/Tokyo")
        val takenAt = Instant.parse("2026-06-10T00:00:00Z") // 09:00 in Tokyo, 02:00 in Berlin
        assertEquals(at("2026-06-11T04:00", tokyo), endOfDay(takenAt, zone = tokyo))
        assertEquals(at("2026-06-10T14:00", berlin), endOfDay(takenAt, zone = berlin))
    }

    @Test
    fun laterDayStartKeepsTheProofLonger() {
        assertEquals(at("2026-06-11T06:00"), endOfDay(at("2026-06-10T09:00"), dayStartHour = 6))
    }
}
