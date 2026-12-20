package app.shutterproof.domain

import androidx.annotation.StringRes
import app.shutterproof.R

/**
 * A ready-made checkpoint offered during onboarding. [fallbackEmoji] replaces [emoji] on phones
 * whose system font is too old to draw it.
 */
data class Preset(
    val key: String,
    @StringRes val name: Int,
    val emoji: String,
    @StringRes val statement: Int,
    val expiry: ExpiryRule = ExpiryRule.END_OF_DAY,
    val inRoutine: Boolean = true,
    val suggested: Boolean = false,
    val fallbackEmoji: String? = null,
)

object Presets {
    val all: List<Preset> = listOf(
        Preset("front_door", R.string.preset_front_door, "🚪", R.string.preset_front_door_statement, suggested = true),
        Preset("stove", R.string.preset_stove, "🔥", R.string.preset_stove_statement, suggested = true),
        Preset("straightener", R.string.preset_straightener, "🔌", R.string.preset_straightener_statement),
        // 🪟 needs Android 11 or later.
        Preset("windows", R.string.preset_windows, "🪟", R.string.preset_windows_statement, fallbackEmoji = "🏠"),
        Preset("back_door", R.string.preset_back_door, "🔑", R.string.preset_back_door_statement),
        Preset("garage", R.string.preset_garage, "🚗", R.string.preset_garage_statement),
        Preset(
            "parking", R.string.preset_parking, "🅿️", R.string.preset_parking_statement,
            expiry = ExpiryRule.UNTIL_CLEARED, inRoutine = false,
        ),
    )

    /** Includes some newer emoji: the editor shows only the ones the phone can draw. */
    val emojiSuggestions: List<String> = listOf(
        "🚪", "🔑", "🔥", "🔌", "🪟", "🚗", "🅿️", "💡",
        "🚰", "🧺", "🐾", "🔐", "🚲", "🏠", "🧳", "✅",
    )
}
