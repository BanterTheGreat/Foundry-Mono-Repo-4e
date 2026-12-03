package dev.modern4e.builder.screenshots

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import dev.modern4e.builder.*
import dev.modern4e.builder.ui.screens.PowerBlock
import dev.modern4e.builder.ui.theme.FolioTheme
import dev.modern4e.builder.ui.theme.Paper
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * The usable window of a Pixel 7 Pro: 411 x 891 dp, less an estimated 48 dp status bar and 24 dp gesture bar, which the
 * app does not draw under.
 */
private const val Pixel7Pro = "w411dp-h819dp-port-420dpi"

/**
 * Renders pictures of the app from the bundled rules and shared fixtures, for review by eye. Nothing is compared or
 * asserted. Run with `-Pscreenshots`; the PNGs land in `android/build/screenshots/`.
 */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = Pixel7Pro)
class Screenshots {
    @get:Rule val compose = createComposeRule()

    private val context get() = RuntimeEnvironment.getApplication()

    private fun picture(name: String) = "build/screenshots/$name.png"

    /** A session holding only [document], opened on [page]. */
    private fun open(document: CharacterDocument, page: String): BuilderSession = runBlocking {
        File(context.filesDir, "characters").deleteRecursively()
        val store = AndroidCharacterStore(context)
        check(store.save(document, SaveMode.CREATE) is ContractResult.Available)
        val model = BuilderSession(store, AndroidContentSource(context.assets)) { document }
        model.loadCharacters()
        model.run { load(document.id) }
        check(model.errors.isEmpty()) { model.errors.joinToString { it.message } }
        model.page = page
        model
    }

    private fun show(model: BuilderSession) {
        val exchange = object : FileExchange {
            override suspend fun receive(): ContractResult<ExchangeFile?> = ContractResult.Available(null)
            override suspend fun deliver(file: ExchangeFile): ContractResult<Unit> = ContractResult.Available(Unit)
        }
        compose.setContent { BuilderApp(model, exchange) }
        compose.waitForIdle()
    }

    @Test fun powerBlock() {
        showPowerBlock("modern4e.power.fighter-power1008")
        compose.onNodeWithTag("component").captureRoboImage(picture("power-block"))
    }

    // Opened from a card on its own: the screen capture layers a dialog under the picker sheet that opened it.
    @Test fun traitDialog() {
        showPowerBlock("modern4e.power.fighter-power1524")
        compose.onNodeWithText("Reliable").performClick()
        compose.waitForIdle()
        // The dialog fades in, which the idle wait does not cover.
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
        captureScreenRoboImage(picture("trait-dialog"))
    }

    /** Put the card for the bundled power [entryId] on an otherwise empty screen. */
    private fun showPowerBlock(entryId: String) {
        val document = RegressionFighter.document()
        val entry = runBlocking {
            val catalog = (ContentCatalog.open(AndroidContentSource(context.assets), "modern4e.classes", document.packages)
                as ContractResult.Available).value
            (catalog.lookup(entryId) as ContractResult.Available).value!!.entry
        }
        compose.setContent {
            FolioTheme {
                Surface(Modifier.fillMaxSize(), color = Paper) {
                    Box { Box(Modifier.testTag("component").padding(20.dp)) { PowerBlock(entry) } }
                }
            }
        }
    }

    @Test fun statsAtLevel19() {
        show(open(RegressionFighter.document(), "stats"))
        captureScreenRoboImage(picture("stats-level-19"))
    }

    @Test fun levelsTop() {
        show(open(RegressionFighter.document(), "progression"))
        captureScreenRoboImage(picture("levels-top"))
    }

    @Test fun atWillPickerSheet() {
        openPowerPicker("modern4e.power.fighter-power992")
        captureScreenRoboImage(picture("power-picker-sheet"))
    }

    @Test fun dailyPickerSheet() {
        openPowerPicker("modern4e.power.fighter-power1524")
        captureScreenRoboImage(picture("power-picker-daily"))
    }

    /** Tap the saved power [entryId] on Levels and wait for the picker it opens. */
    private fun openPowerPicker(entryId: String) {
        val document = RegressionFighter.document()
        val power = document.levels.flatMap { it.entries }.first { it.selection.entryId == entryId }.selection.savedTitle
        show(open(document, "progression"))
        compose.onNodeWithText(power).performScrollTo().performClick()
        // The sheet lists its options once the background eligibility check finishes.
        compose.waitUntil(60_000) {
            compose.onAllNodes(hasContentDescription("Powers pages")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
    }
}
