package store.taleemerp.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import store.taleemerp.app.ui.admin.CollectState
import store.taleemerp.app.ui.admin.LineInput
import store.taleemerp.app.ui.admin.METHODS_WITH_REFERENCE
import store.taleemerp.app.ui.admin.money
import store.taleemerp.app.ui.admin.monthAmounts
import store.taleemerp.app.ui.admin.pressed
import store.taleemerp.app.ui.admin.sixMonths
import store.taleemerp.app.ui.admin.spread
import store.taleemerp.core.designsystem.KEY_DELETE
import store.taleemerp.core.designsystem.MonthAmount
import store.taleemerp.core.network.ApiClient
import store.taleemerp.core.network.OpenFeeInvoice
import store.taleemerp.core.network.PaymentsPage
import store.taleemerp.core.network.ReportPage

class FeesTest {
    @Test
    fun typedMoneyAndTotals() {
        assertEquals(2500.0, money("2,500"), 0.0)
        assertEquals(0.0, money(""), 0.0)
        val s = CollectState(lines = mapOf(1L to LineInput("3000"), 2L to LineInput("1700", "200"), 3L to LineInput("")))
        assertEquals(4700.0, s.total, 0.0)
        assertEquals(200.0, s.discount, 0.0)
        assertTrue("jazzcash" in METHODS_WITH_REFERENCE && "cash" !in METHODS_WITH_REFERENCE)
    }

    private val invoices = listOf(
        OpenFeeInvoice(3, title = "December", dueDate = "2026-12-10", balance = 2500.0), OpenFeeInvoice(1, title = "October", dueDate = "2026-10-10", balance = 2500.0),
        OpenFeeInvoice(2, title = "November", dueDate = "2026-11-10", balance = 1000.1),
    )
    private fun Map<Long, LineInput>.amounts() = mapValues { it.value.amount }

    @Test
    fun a_typed_amount_pays_the_oldest_invoices_first() {
        val (some, none) = spread(3000.0, invoices, emptyMap())
        assertEquals(mapOf(1L to "2500", 2L to "500", 3L to ""), some.amounts())
        assertEquals(0.0, none, 0.0)
        assertEquals(mapOf(1L to "2500", 2L to "1000.10", 3L to "2500"), spread(6000.1, invoices, emptyMap()).first.amounts())
        val (all, over) = spread(7000.0, invoices, emptyMap())
        assertEquals("more than is due is never put on an invoice", 6000.1, all.values.sumOf { money(it.amount) }, 0.001)
        assertEquals(999.9, over, 0.0)
        // A discount counts as paid.
        val (withDiscount, rest) = spread(2000.0, invoices, mapOf(1L to LineInput("", "500")))
        assertEquals(mapOf(1L to "2000", 2L to "", 3L to ""), withDiscount.amounts())
        assertEquals("500", withDiscount.getValue(1).discount)
        assertEquals(0.0, rest, 0.0)
        assertEquals(mapOf(1L to "", 2L to "", 3L to ""), spread(0.0, invoices, emptyMap()).first.amounts())
    }

    @Test
    fun the_number_keys() {
        assertEquals("the first digit starts a new amount", "2", pressed("2", null, 5000.0))
        assertEquals("25", pressed("5", "2", 2.0))
        assertEquals("2000", pressed("000", "2", 2.0))
        assertEquals("nothing before the zeros", "", pressed("000", null, 5000.0))
        assertEquals("deleting starts from what is there", "500", pressed(KEY_DELETE, null, 5000.0))
        assertEquals("1250.5", pressed(KEY_DELETE, null, 1250.55))
        assertEquals("the point goes with the last decimal", "1250", pressed(KEY_DELETE, "1250.5", 1250.5))
        assertEquals("", pressed(KEY_DELETE, "2", 2.0))
        assertEquals("", pressed(KEY_DELETE, "", 0.0))
        assertEquals("7", pressed("7", "0", 0.0))
        assertEquals("at most seven digits", "1234567", pressed("8", "1234567", 1234567.0))
        assertEquals("12345", pressed("000", "12345", 12345.0))
    }

    @Test
    fun six_months_from_the_schools_own_report() {
        assertEquals("2026-07-01" to "2026-12-31", sixMonths("2026-12-24"))
        assertEquals("2025-09-01" to "2026-02-28", sixMonths("2026-02-10"))
        fun report(vararg rows: Pair<String, Int>) = ApiClient.json.decodeFromString(ReportPage.serializer(), """{"report":{"key":"fee-collection","title":"Fee collection"},"result":{"columns":[],"rows":[${rows.joinToString(",") { """{"period":"${it.first}","receipts":3,"m_cash":1,"amount":${it.second}}""" }}]}}""")
        assertEquals(
            "a month without payments is 0; the time before the first payment is not shown",
            listOf(MonthAmount("2026-09", 980000.0), MonthAmount("2026-10", 0.0), MonthAmount("2026-11", 1180000.0), MonthAmount("2026-12", 1235000.0)),
            monthAmounts(report("Sep 2026" to 980000, "Nov 2026" to 1180000, "Dec 2026" to 1235000), "2026-12-24"),
        )
        assertEquals(emptyList<MonthAmount>(), monthAmounts(report(), "2026-12-24"))
    }

    @Test
    fun readsTheWebsiteReceiptsPage() {
        val p = ApiClient.json.decodeFromString(PaymentsPage.serializer(), """
            {"items":{"data":[{"id":5,"receipt_no":"RCP-000005","receipt_group":"RCP-000005","paid_on":"2026-12-09","amount":4000.0,"discount":0.0,
              "method":"Cash","reference":null,"status":"valid","reverse_reason":null,"student":{"id":1,"name":"Ahmed","admission_no":"ADM-1"},"by":"Owner",
              "pdf_url":"https://x/api/v1/admin/fees/receipts/RCP-000005/pdf"}],"current_page":1,"last_page":2,"total":31,"per_page":30},
             "filters":{},"methods":{"cash":"Cash"},"totals":{"amount":4000.0,"discount":0.0,"count":1},"can":{"reverse":true}}
        """.trimIndent())
        assertEquals("RCP-000005", p.items.data[0].receiptGroup)
        assertEquals(2, p.items.lastPage)
        assertTrue(p.can.reverse)
    }
}
