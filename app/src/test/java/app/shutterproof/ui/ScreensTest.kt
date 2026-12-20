package app.shutterproof.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import app.shutterproof.data.Checkpoint
import app.shutterproof.data.PhotoStore
import app.shutterproof.data.Proof
import app.shutterproof.data.Settings
import app.shutterproof.domain.CheckpointState
import app.shutterproof.domain.ExpiryRule
import app.shutterproof.ui.board.BoardScreen
import app.shutterproof.ui.manage.EditorScreen
import app.shutterproof.ui.onboarding.OnboardingScreen
import app.shutterproof.ui.settings.SettingsScreen
import app.shutterproof.ui.theme.ShutterproofTheme
import app.shutterproof.ui.viewer.ViewerScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Renders the main screens on the JVM with sample data, checks what they show, and saves
 * screenshots to app/build/screenshots for review.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = Application::class, qualifiers = "w400dp-h860dp-xhdpi")
class ScreensTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val now = LocalDateTime.of(2026, 12, 18, 9, 30).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val minute = 60_000L
    private val hour = 60 * minute

    private fun checkpoint(
        id: Long,
        name: String,
        emoji: String,
        statement: String,
        expiry: ExpiryRule = ExpiryRule.END_OF_DAY,
        inRoutine: Boolean = true,
        lastCheckedAt: Long? = null,
    ) = Checkpoint(id, name, emoji, statement, expiry, inRoutine, position = id.toInt(), lastCheckedAt = lastCheckedAt)

    private fun proof(checkpointId: Long, takenAt: Long, expiresAt: Long?) =
        Proof(id = checkpointId, checkpointId = checkpointId, takenAt = takenAt, photo = null, expiresAt = expiresAt)

    private val states by lazy {
        listOf(
            CheckpointState(
                checkpoint(1, "Front door", "🚪", "Front door is LOCKED"),
                proof(1, takenAt = now - 25 * minute, expiresAt = now + 18 * hour),
            ),
            CheckpointState(checkpoint(2, "Stove", "🔥", "Stove is OFF", lastCheckedAt = now - 26 * hour), proof = null),
            // Expired a minute ago but not deleted yet: must not count as checked.
            CheckpointState(
                checkpoint(3, "Straightener", "🔌", "Straightener is UNPLUGGED"),
                proof(3, takenAt = now - 13 * hour, expiresAt = now - minute),
            ),
            CheckpointState(
                checkpoint(4, "Parking", "🅿️", "Parked here", ExpiryRule.UNTIL_CLEARED, inRoutine = false),
                proof(4, takenAt = now - 50 * hour, expiresAt = null),
            ),
        )
    }

    @Test
    fun boardCountsOnlyCurrentProofs() {
        rule.setContent {
            ShutterproofTheme(darkTheme = false) {
                BoardScreen(states, now, PhotoStore(rule.activity), {}, {}, {}, {}, {}, {})
            }
        }
        snapshot("board")
        rule.onNodeWithText("Front door").assertIsDisplayed()
        rule.onNodeWithText("1 of 3 checked").assertIsDisplayed()
        rule.onAllNodesWithText("Not checked today").assertCountEquals(2)
        // The FAB's text is hidden from accessibility, so its label must come from the icon.
        rule.onNodeWithContentDescription("Leaving").assertIsDisplayed().assertHasClickAction()
    }

    @Test
    fun viewerShowsStatementAndTime() {
        rule.setContent {
            ShutterproofTheme(darkTheme = true) {
                ViewerScreen(states, now, initialCheckpointId = 1, photos = PhotoStore(rule.activity), {}, {}, {})
            }
        }
        rule.onNodeWithText("🚪  Front door is LOCKED").assertIsDisplayed()
        rule.onNodeWithText("Check again").assertIsDisplayed()
        snapshot("viewer")
    }

    @Test
    fun editorFillsTheStatementFromTheName() {
        var saved: Checkpoint? = null
        rule.setContent {
            ShutterproofTheme(darkTheme = false) {
                EditorScreen(existing = null, onBack = {}, onSave = { saved = it }, onDelete = {})
            }
        }
        rule.onAllNodes(hasSetTextAction())[0].performTextInput("Garage")
        snapshot("editor")
        rule.onNodeWithText("Save").performClick()
        assertEquals("Garage", saved?.name)
        assertEquals("Garage is OFF", saved?.statement)
        assertEquals(ExpiryRule.END_OF_DAY, saved?.expiry)
    }

    @Test
    fun settingsShowTheDayStart() {
        rule.setContent {
            ShutterproofTheme(darkTheme = false) {
                SettingsScreen(Settings(), onBack = {}, onDayStartHour = {}, onTheme = {}, onDeleteAllProofs = {})
            }
        }
        rule.onNodeWithText("New day starts at").assertIsDisplayed()
        rule.onNodeWithText("Private by design").assertExists()
        snapshot("settings")
    }

    @Test
    fun onboardingAddsTheSuggestedCheckpoints() {
        var added: List<Checkpoint> = emptyList()
        rule.setContent {
            ShutterproofTheme(darkTheme = false) {
                OnboardingScreen(onAddCheckpoints = { added = it }, onFinish = {})
            }
        }
        snapshot("onboarding-welcome")
        rule.onNodeWithText("Get started").performClick()
        rule.onNodeWithText("What do you double-check?").assertIsDisplayed()
        snapshot("onboarding-pick")
        rule.onNodeWithText("Continue").performClick()
        assertEquals(listOf("Front door", "Stove"), added.map { it.name })
        rule.onNodeWithText("Camera access").assertIsDisplayed()
    }

    private fun snapshot(name: String) {
        rule.waitForIdle()
        val bitmap = try {
            rule.onRoot().captureToImage().asAndroidBitmap()
        } catch (e: RuntimeException) {
            val view = rule.activity.window.decorView
            Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }
        }
        val dir = File("build/screenshots").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
