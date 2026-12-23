package store.taleemerp.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import store.taleemerp.core.designsystem.Accent
import store.taleemerp.core.designsystem.Button
import store.taleemerp.core.designsystem.ChipRow
import store.taleemerp.core.designsystem.DarkSummary
import store.taleemerp.core.designsystem.Dimens
import store.taleemerp.core.designsystem.ErrorNote
import store.taleemerp.core.designsystem.Hero
import store.taleemerp.core.designsystem.HeroHeadline
import store.taleemerp.core.designsystem.IconTile
import store.taleemerp.core.designsystem.LargeTitle
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.designsystem.MarkKind
import store.taleemerp.core.designsystem.MarkToggle
import store.taleemerp.core.designsystem.Pill
import store.taleemerp.core.designsystem.PillTone
import store.taleemerp.core.designsystem.PrimaryButton
import store.taleemerp.core.designsystem.QuickTile
import store.taleemerp.core.designsystem.RowDivider
import store.taleemerp.core.designsystem.ScreenHeader
import store.taleemerp.core.designsystem.SearchField
import store.taleemerp.core.designsystem.SectionHeader
import store.taleemerp.core.designsystem.SegmentedControl
import store.taleemerp.core.designsystem.SoftButton
import store.taleemerp.core.designsystem.StatCard
import store.taleemerp.core.designsystem.TCard
import store.taleemerp.core.designsystem.TaleemTheme
import store.taleemerp.core.designsystem.TextButton
import store.taleemerp.core.designsystem.TextInput
import store.taleemerp.core.designsystem.ThemeMode
import store.taleemerp.core.designsystem.TkIcons

/** One picture of every token and shared part (D01…), in light, dark and with the largest text. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h2150dp-xhdpi")
class DesignSheetTest {
    @get:Rule
    val compose = createComposeRule()

    private fun shot(name: String, dark: Boolean = false, fontScale: Float = 1f, content: @Composable () -> Unit) {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                TaleemTheme(if (dark) ThemeMode.Dark else ThemeMode.Light) { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { content() } }
            }
        }
        compose.assertAmountsWhole(name)
        compose.onRoot().captureRoboImage("screenshots/$name.png")
    }

    @Test fun sheet_light() = shot("D01_design_sheet") { Sheet() }

    @Test fun sheet_dark() = shot("D02_design_sheet_dark", dark = true) { Sheet() }

    @Test
    @Config(qualifiers = "w320dp-h3600dp-xhdpi")
    fun sheet_small_phone_largest_text() = shot("D03_design_sheet_small_text_200", fontScale = 2f) { Sheet() }

    @Test fun icons_light() = shot("D04_icons") { IconSheet() }

    @Test fun icons_dark() = shot("D05_icons_dark", dark = true) { IconSheet() }

    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    private fun Sheet() {
        val c = LocalTaleemColors.current
        Column(Modifier.padding(Dimens.Side), verticalArrangement = Arrangement.spacedBy(Dimens.Gap)) {
            ScreenHeader("Section title 18", "Small text 13.5", onBack = {})
            LargeTitle("Certificates", "Large title 34")
            Hero(Modifier.fillMaxWidth()) {
                HeroHeadline("Light a lamp of learning, ", "it lights others", ".")
                Text("Small text on the header", color = c.heroMuted, style = MaterialTheme.typography.bodySmall)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                QuickTile(TkIcons.Attendance, "Attendance", {}, Modifier.weight(1f))
                QuickTile(TkIcons.Wallet, "Collect", {}, Modifier.weight(1f))
                QuickTile(TkIcons.AddPerson, "Admission", {}, Modifier.weight(1f))
                QuickTile(TkIcons.Grid, "More", {}, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.Gap)) {
                StatCard("Students", "1,111", Modifier.weight(1f), TkIcons.Students)
                StatCard("Fees owed", "8,888", Modifier.weight(1f), TkIcons.Document, Accent.Gold, valueColor = c.warning)
            }
            DarkSummary("Collected this month", "Rs 1,235,000")
            SectionHeader("Section title", link = "Link", onLink = {})
            TCard(padding = PaddingValues(0.dp), spacing = 0.dp) {
                listOf(Triple("Ahmed Raza", "Paid", PillTone.Good), Triple("Ayesha Khan", "Waiting", PillTone.Warn), Triple("Bilal Hussain", "Rs 5,000", PillTone.Bad), Triple("Fatima Noor", "On trial", PillTone.Info), Triple("Hamza Ali", "ADM-0005", PillTone.Muted)).forEachIndexed { i, (name, status, tone) ->
                    if (i > 0) RowDivider(Modifier.padding(start = 74.dp))
                    Row(Modifier.fillMaxWidth().heightIn(min = Dimens.Row).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        store.taleemerp.core.designsystem.Avatar(name)
                        Column(Modifier.weight(1f)) {
                            Text(name, style = MaterialTheme.typography.titleMedium)
                            Text("Class 5 – A, Roll ${i + 1}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Pill(status, tone)
                    }
                }
            }
            SearchField("", {}, "Search 412 students")
            SegmentedControl(listOf("Phone", "Email or ID"), 0, {})
            ChipRow(listOf("All", "Class 1", "Class 2", "Class 3"), "All", { it }, {})
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MarkToggle("P", true, MarkKind.Good, {}, "Present"); MarkToggle("A", true, MarkKind.Bad, {}, "Absent")
                MarkToggle("L", true, MarkKind.Warn, {}, "Late"); MarkToggle("Lv", true, MarkKind.Info, {}, "Leave"); MarkToggle("P", false, MarkKind.Good, {}, "Not marked")
            }
            TextInput("", {}, "Mobile number", prefix = "+92", placeholder = "300 1234567")
            TextInput("abc", {}, "Amount", prefix = "Rs", error = "Enter a number.")
            ErrorNote("No internet connection.")
            PrimaryButton("Main action", {})
            SoftButton(onClick = {}, modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.Button)) { Icon(TkIcons.Share, null, Modifier.size(20.dp)); Text("  Other action") }
            Button(onClick = {}, modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.Button), enabled = false) { Text("Not possible now") }
            TextButton(onClick = {}) { Text("Text only") }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val s = MaterialTheme.colorScheme
                listOf(s.background, s.surface, s.onSurface, s.onSurfaceVariant, c.divider, c.button, c.link, c.soft, c.hero, c.heroEnd, c.tile, c.selectorTrack, c.selectorThumb, c.danger, c.good, c.attention, c.problem, c.information).forEach { Swatch(it) }
            }
        }
    }

    @Composable
    private fun Swatch(color: Color) = Box(Modifier.size(34.dp).background(MaterialTheme.colorScheme.outline).padding(1.dp).background(MaterialTheme.colorScheme.background).background(color))

    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    private fun IconSheet() {
        val icons = TkIcons::class.java.methods.filter { it.returnType == ImageVector::class.java }.sortedBy { it.name }.map { it.invoke(TkIcons) as ImageVector }
        FlowRow(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            icons.forEachIndexed { i, icon ->
                Column(Modifier.size(84.dp, 100.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(icon, null, Modifier.size(24.dp), tint = LocalTaleemColors.current.link)
                        IconTile(icon, accent = Accent.entries[i % 3])
                    }
                    Text(icon.name, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }
        }
    }
}
