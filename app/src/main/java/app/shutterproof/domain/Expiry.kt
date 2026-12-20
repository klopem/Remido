package app.shutterproof.domain

import java.time.Duration
import java.time.Instant
import java.time.ZoneId

object Expiry {
    /**
     * A proof never disappears sooner than this, so a bedtime check still answers
     * "did I lock up last night?" the next morning.
     */
    val MIN_LIFETIME: Duration = Duration.ofHours(12)

    /** When a proof taken at [takenAt] should be deleted, or null to keep it until cleared. */
    fun expiresAt(rule: ExpiryRule, takenAt: Instant, zone: ZoneId, dayStartHour: Int): Instant? =
        when (rule) {
            ExpiryRule.UNTIL_CLEARED -> null
            ExpiryRule.END_OF_DAY -> maxOf(nextDayStart(takenAt, zone, dayStartHour), takenAt + MIN_LIFETIME)
        }

    /** The first moment strictly after [after] at which a new day starts ([dayStartHour]:00 local time). */
    fun nextDayStart(after: Instant, zone: ZoneId, dayStartHour: Int): Instant {
        require(dayStartHour in 0..23) { "dayStartHour must be between 0 and 23, was $dayStartHour" }
        val date = after.atZone(zone).toLocalDate()
        val sameDay = date.atTime(dayStartHour, 0).atZone(zone).toInstant()
        return if (sameDay.isAfter(after)) {
            sameDay
        } else {
            date.plusDays(1).atTime(dayStartHour, 0).atZone(zone).toInstant()
        }
    }
}
