package store.taleemerp.app

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import store.taleemerp.app.navigation.RoleNav
import store.taleemerp.app.ui.home.ComingSoon
import store.taleemerp.app.ui.home.HomeContent
import store.taleemerp.app.ui.home.HomeUi
import store.taleemerp.app.ui.home.ShellFrame
import store.taleemerp.app.ui.login.LoginContent
import store.taleemerp.app.ui.login.LoginState
import store.taleemerp.app.ui.school.FindSchoolContent
import store.taleemerp.app.ui.school.FindSchoolState
import store.taleemerp.core.designsystem.TaleemTheme
import store.taleemerp.core.designsystem.ThemeMode
import store.taleemerp.core.network.Child
import store.taleemerp.core.network.Me
import store.taleemerp.core.network.MeSchool
import store.taleemerp.core.network.MeUser
import store.taleemerp.core.network.School
import store.taleemerp.core.network.Subscription

/**
 * Renders the main screens on different screen sizes and in dark mode, so the
 * layout can be checked without a phone. Images go to app/screenshots/.
 * Sizes: small phone 360x640, tall phone 411x891, tablet landscape 1280x800.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class ScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val schools = listOf(
        School("al-noor", "Al-Noor Public School", "school", "Lahore"),
        School("iqra-academy", "Iqra Academy of Sciences", "academy", "Faisalabad"),
        School("noor-girls", "Noor Girls High School & College, Model Town Campus", "school", "Lahore"),
    )

    private val parent = Me(
        user = MeUser(1, "Muhammad Raza", "parent", roleLabel = "Parent", phone = "+923001112233"),
        school = MeSchool("al-noor", "Al-Noor Public School", modules = listOf("fees", "exams", "homework", "portal", "communication")),
        permissions = listOf("portal.access"),
        children = listOf(Child(11, "Ahmed Raza", "AN-0012", "Class 5 - A"), Child(12, "Sara Raza", "AN-0031", "Class 2 - B")),
    )

    private val owner = Me(
        user = MeUser(2, "Ayesha Khan", "staff", isOwner = true, roleLabel = "Owner / Admin"),
        school = MeSchool("al-noor", "Al-Noor Public School", modules = listOf("fees", "exams", "homework", "portal", "communication", "payroll")),
        subscription = Subscription(status = "trial", expiring = true, daysLeft = 5),
    )

    private fun shot(name: String, dark: Boolean = false, content: @Composable () -> Unit) {
        compose.setContent {
            TaleemTheme(if (dark) ThemeMode.Dark else ThemeMode.Light) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { content() }
            }
        }
        compose.onRoot().captureRoboImage("screenshots/$name.png")
    }

    @Composable
    private fun home(me: Me) {
        val items = RoleNav.items(me.user.userType, me.user.isOwner, me.permissions, me.school.modules)
        ShellFrame(items, "home", {}, online = true, schoolName = me.school.name, schoolLogo = null) { _, wide ->
            HomeContent(me, HomeUi(), items, wide, {}, {}, {})
        }
    }

    @Test @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun findSchool_smallPhone() = shot("01_find_school_small_phone") {
        FindSchoolContent(FindSchoolState(query = "noor", results = schools, searched = true), {}, {})
    }

    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun login_withError_tallPhone() = shot("02_login_error_tall_phone") {
        LoginContent(LoginState(login = "0300-1112233", loginError = "These credentials do not match our records."), schools[0], {}, {}, {}, {})
    }

    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun parentHome_tallPhone() = shot("03_parent_home_tall_phone") { home(parent) }

    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi-night")
    fun parentHome_dark() = shot("04_parent_home_dark", dark = true) { home(parent) }

    @Test @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun ownerHome_smallPhone() = shot("05_owner_home_small_phone") { home(owner) }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun ownerHome_tablet() = shot("06_owner_home_tablet") { home(owner) }

    @Test @Config(qualifiers = "w891dp-h411dp-land-xxhdpi")
    fun login_landscapePhone() = shot("07_login_landscape") {
        LoginContent(LoginState(), schools[2], {}, {}, {}, {})
    }

    @Test @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun comingSoon() = shot("08_coming_soon") {
        ComingSoon(RoleNav.items("parent", false, emptyList(), listOf("fees")).first { it.key == "fees" }, null)
    }
}
