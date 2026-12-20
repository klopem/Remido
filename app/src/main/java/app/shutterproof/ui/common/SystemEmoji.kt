package app.shutterproof.ui.common

import android.graphics.Paint
import app.shutterproof.domain.Preset
import app.shutterproof.domain.Presets

/**
 * Which emoji the phone's own font can draw. Widgets, the Quick Settings tile and shortcuts are
 * drawn by the system, without the app's emoji support, so an emoji newer than the system font
 * would show up there as an empty box.
 */
object SystemEmoji {
    private val paint = Paint()
    private val known = HashMap<String, Boolean>()

    @Synchronized
    fun canDraw(emoji: String): Boolean = known.getOrPut(emoji) {
        // Without the emoji-style selector the system still draws the symbol, which is enough.
        paint.hasGlyph(emoji) || paint.hasGlyph(emoji.removeSuffix("\uFE0F"))
    }

    /** The icon suggestions this phone can draw. */
    val suggestions: List<String> by lazy { Presets.emojiSuggestions.filter(::canDraw) }
}

/** The preset's emoji, or its fallback if this phone can't draw it. */
val Preset.deviceEmoji: String
    get() = fallbackEmoji?.takeUnless { SystemEmoji.canDraw(emoji) } ?: emoji
