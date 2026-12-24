package store.taleemerp.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import store.taleemerp.app.ui.admin.FeeActions
import store.taleemerp.app.ui.admin.CollectFeeScreen
import store.taleemerp.app.ui.admin.CollectState
import store.taleemerp.app.ui.admin.FeesBoardScreen
import store.taleemerp.app.ui.admin.LineInput
import store.taleemerp.app.ui.admin.ReceiptPage
import store.taleemerp.app.ui.admin.ReceiptView
import store.taleemerp.core.network.CollectPage
import store.taleemerp.core.network.FamilyChild
import store.taleemerp.core.network.OpenFeeInvoice
import store.taleemerp.app.ui.admin.ReceiptsScreen
import store.taleemerp.app.ui.admin.ReceiptsState
import store.taleemerp.app.ui.parent.FeesScreen
import store.taleemerp.app.ui.parent.ParentHome
import store.taleemerp.core.data.Resource
import store.taleemerp.core.designsystem.TaleemTheme
import store.taleemerp.core.designsystem.ThemeMode
import store.taleemerp.core.network.*
import store.taleemerp.core.util.Formats

/** Money never wraps and is never cut, on any phone width and with any text size. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w900dp-h2400dp-mdpi")
class MoneyTest {
    @get:Rule
    val compose = createComposeRule()

    private val widths = listOf(320, 360, 411, 520, 800)
    private val textSizes = listOf(1f, 1.3f, 1.5f, 2f)

    /** Shows [content] at every width and text size and checks every amount each time. [open] is a card to open first. */
    private fun everywhere(atLeast: Int, check: (width: Int, text: Float, shown: List<ShownAmount>) -> Unit = { _, _, _ -> }, open: String? = null, content: @Composable () -> Unit) {
        var width by mutableStateOf(widths[0])
        var text by mutableStateOf(textSizes[0])
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, text)) {
                TaleemTheme(ThemeMode.Light) { Box(Modifier.width(width.dp)) { content() } }
            }
        }
        open?.let { compose.onNodeWithText(it).performClick() }
        for (w in widths) for (t in textSizes) {
            width = w; text = t
            compose.waitForIdle()
            val shown = compose.assertAmountsWhole("$w dp, text ${(t * 100).toInt()}%")
            assertTrue("$w dp, text $t: only ${shown.size} amounts found", shown.size >= atLeast)
            check(w, t, shown)
        }
    }

    private val million = Formats.money(1235000.0)
    private fun board(month: Double) = FeesBoard(
        FeesSummary(48500.0, month, 386750.0),
        listOf(TodayReceipt("RCP-2201", "Ahmed Raza", 1235000.0, "Cash"), TodayReceipt("RCP-2202", "Ayesha Siddiqa Chaudhry", 9500.5, "Cash")),
        listOf(OverdueFamily(3, "Muhammad Abdullah Siddiqui", "ADM-0044", "Class 5 B", 1235000.0, "2026-10-10", 3, "Imran Khan", "0333-4445566")),
    )

    @Test
    fun fees_board_keeps_every_amount_on_one_line() = everywhere(
        atLeast = 6,
        check = { w, t, shown ->
            assertEquals("month, a receipt and an overdue family", 3, shown.count { it.text == million })
            if (w >= 360 && t == 1f) shown.forEach { assertTrue("$w dp: ${it.text} is drawn at ${it.scale} of its size", it.scale > 0.99f) }
        },
    ) {
        FeesBoardScreen(Resource(board(1235000.0)), "Al-Noor Public School", {}, listOf("collect" to "Collect", "receipts" to "Receipts", "expenses" to "Expenses"), {}, {})
    }

    @Test
    fun fees_board_of_a_very_large_school() = everywhere(atLeast = 6) {
        FeesBoardScreen(Resource(board(123456789.5)), "Al-Noor Public School", {}, onCollectFor = {})
    }

    @Test
    fun parent_fees_keep_every_amount_on_one_line() = everywhere(atLeast = 7, open = "Monthly fee and admission fee") {
        FeesScreen(
            Resource(
                FeesPage(
                    FeeTotals(1235000.0, 1235000.0, "2026-12-10", LastPaid("2026-11-08", 1235000.0)),
                    listOf(Invoice(1, "INV-1", "Monthly fee and admission fee", "2026-12", "2026-12-10", 2470000.0, 1235000.0, 1235000.0, "partial", listOf(InvoiceLine("Tuition fee for the year", 1235000.0)))),
                    listOf(Receipt("RCP-1", "RCP-1", "2026-11-08", 1235000.0, "JazzCash")),
                ),
            ),
            {}, {},
        )
    }

    @Test
    fun parent_home_keeps_every_amount_on_one_line() = everywhere(atLeast = 2) {
        ParentHome(Resource(PortalSummary(SummaryChild(1, "Muhammad Abdullah Siddiqui"), Modules(fees = true), "2026-12-24", ChildSummaryBlock(fees = FeeTotals(2470000.0, 1235000.0, "2026-12-10")))), {}, {}, {}, {}, now = 570)
    }

    @Test
    fun receipts_keep_every_amount_on_one_line() = everywhere(atLeast = 3) {
        val rows = listOf(PaymentRow(1, "RCP-1", "RCP-1", "2026-12-12", 1235000.0, student = PaymentStudent(1, "Muhammad Abdullah Siddiqui")))
        ReceiptsScreen(ReceiptsState(page = PaymentsPage(WebPage(rows), PaymentTotals(1235000.0, 386750.0, 1)), rows = rows), object : FeeActions {})
    }

    @Test
    fun collect_fee_keeps_every_amount_on_one_line() = everywhere(atLeast = 4) {
        val page = CollectPage(listOf(FamilyChild(1, "Muhammad Abdullah Siddiqui", className = "Class 5 B", invoices = listOf(OpenFeeInvoice(11, title = "December", dueDate = "2026-12-10", balance = 1235000.0, overdue = true)))), methods = mapOf("cash" to "Cash"))
        CollectFeeScreen(CollectState(studentId = 1, page = page, direct = true, lines = mapOf(11L to LineInput("1200000"))), object : FeeActions {}, {}, {})
    }

    @Test
    fun a_receipt_keeps_every_amount_on_one_line() = everywhere(atLeast = 3) {
        ReceiptPage(ReceiptView("RCP-1", "Muhammad Abdullah Siddiqui", "ADM-1", 1235000.0, 386750.0, "Bank transfer / deposit", "77120", "2026-12-12", balance = 1235000.0), "Al-Noor Public School", object : FeeActions {})
    }
}
