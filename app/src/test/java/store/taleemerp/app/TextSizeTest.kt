package store.taleemerp.app

import android.content.Context
import android.content.res.Configuration
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import store.taleemerp.app.look.TextSize
import store.taleemerp.app.look.TextSizeChoice
import store.taleemerp.app.look.TextSizes
import store.taleemerp.app.look.textScale
import store.taleemerp.core.designsystem.TaleemTheme
import store.taleemerp.core.designsystem.ThemeMode

/** The text fits the screen by itself; who needs larger letters chooses them in the app. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h740dp-xhdpi")
class TextSizeTest {
    @get:Rule
    val compose = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val sizes = TextSizes(context)

    @Before fun forget() { context.getSharedPreferences("look", Context.MODE_PRIVATE).edit().clear().commit() }

    private fun phone(text: Float, width: Int = 360) = Configuration().apply { fontScale = text; smallestScreenWidthDp = width }

    @Test
    fun a_page_looks_the_same_on_every_phone() {
        assertEquals("normal phone", 1f, textScale(TextSize.Fit, 1f, 360), 0.001f)
        assertEquals("large phone", 1f, textScale(TextSize.Fit, 1f, 412), 0.001f)
        assertEquals("tablet", 1f, textScale(TextSize.Fit, 1f, 800), 0.001f)
        assertEquals("small phone", 0.9f, textScale(TextSize.Fit, 1f, 320), 0.001f)
        assertEquals("a phone set to 200%", 1.15f, textScale(TextSize.Fit, 2f, 360), 0.001f)
        assertEquals("a small phone set to 200%", 0.95f, textScale(TextSize.Fit, 2f, 320), 0.001f)
        assertEquals("never too small to read", 0.85f, textScale(TextSize.Fit, 0.7f, 280), 0.001f)
        assertEquals("width not known", 1f, textScale(TextSize.Fit, 1f, 0), 0.001f)
    }

    @Test
    fun who_chooses_larger_letters_gets_them_on_every_phone() {
        for (phone in listOf(0.85f, 1f, 1.3f, 2f)) for (width in listOf(320, 360, 412)) {
            val (fit, large, largest) = TextSize.entries.map { textScale(it, phone, width) }
            assertTrue("$phone, $width dp: $fit, $large, $largest", fit < large && large < largest)
        }
        assertEquals("as large as the phone says", 2f, textScale(TextSize.Largest, 2f, 360), 0.001f)
    }

    @Test
    fun it_asks_once_and_only_where_the_phone_is_set_to_large_text() {
        assertFalse(sizes.mayAsk(phone(1f)))
        assertFalse(sizes.mayAsk(phone(1.15f)))
        assertTrue(sizes.mayAsk(phone(1.3f)))
        sizes.choose(TextSize.Fit, Robolectric.buildActivity(ComponentActivity::class.java).setup().get())
        assertFalse("answered", sizes.mayAsk(phone(2f)))
    }

    @Test
    fun the_choice_is_there_at_once_in_the_same_window_and_is_kept() {
        assertEquals(TextSize.Fit, sizes.chosen)
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        var seen = 0f
        activity.setContent { seen = LocalDensity.current.fontScale }
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(1f, seen, 0.001f)
        sizes.choose(TextSize.Largest, activity)
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals("the page knows it", 1.6f, seen, 0.001f)
        assertFalse("the window stays", activity.isChangingConfigurations || activity.isFinishing || activity.isDestroyed)
        assertEquals(TextSize.Largest, TextSizes(context).chosen)
        assertEquals(1.6f, TextSizes(context).scale(phone(1f, 320)), 0.001f)
    }

    private fun show(chosen: TextSize, asking: Boolean, phone: Float, width: Int, dark: Boolean = false, onChoose: (TextSize) -> Unit = {}) = compose.setContent {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, textScale(chosen, phone, width))) {
            TaleemTheme(if (dark) ThemeMode.Dark else ThemeMode.Light) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { TextSizeChoice(chosen, { textScale(it, phone, width) }, asking, onChoose) }
            }
        }
    }

    private fun picture(name: String) {
        compose.assertAmountsWhole(name)
        compose.onRoot().captureRoboImage("screenshots/$name.png")
    }

    @Test
    fun each_size_is_written_as_large_as_it_is() {
        var chosen: TextSize? = null
        show(TextSize.Fit, asking = false, phone = 1f, width = 360) { chosen = it }
        picture("T01_text_size")
        compose.onNodeWithText("Fits the screen").assertIsSelected()
        compose.onNodeWithText("Large").performClick()
        assertEquals(TextSize.Large, chosen)
    }

    @Test @Config(qualifiers = "w320dp-h640dp-xhdpi")
    fun the_question_on_a_small_phone_set_to_large_text() {
        show(TextSize.Fit, asking = true, phone = 2f, width = 320, dark = true)
        picture("T02_text_size_question_small_dark")
    }

    @Test @Config(qualifiers = "w320dp-h640dp-xhdpi")
    fun largest_on_a_small_phone() {
        show(TextSize.Largest, asking = false, phone = 2f, width = 320)
        picture("T03_text_size_largest_small")
    }
}
