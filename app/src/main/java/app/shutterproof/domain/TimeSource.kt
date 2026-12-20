package app.shutterproof.domain

import java.time.Instant
import java.time.ZoneId

/** The clock, behind an interface so expiry rules can be tested. */
interface TimeSource {
    fun now(): Instant

    /** Read fresh on every call, because the user can change time zones while travelling. */
    fun zone(): ZoneId
}

object SystemTimeSource : TimeSource {
    override fun now(): Instant = Instant.now()
    override fun zone(): ZoneId = ZoneId.systemDefault()
}
