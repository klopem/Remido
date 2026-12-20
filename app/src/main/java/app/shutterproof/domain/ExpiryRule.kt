package app.shutterproof.domain

/** How long a proof photo is kept before it is deleted. */
enum class ExpiryRule {
    /** Deleted when a new day starts (the "new day" hour), but kept for at least 12 hours. */
    END_OF_DAY,

    /** Kept until the user clears it: parking spots, lockers, hotel rooms. */
    UNTIL_CLEARED,
}
