package store.taleemerp.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import store.taleemerp.app.ui.admin.CollectState
import store.taleemerp.app.ui.admin.LineInput
import store.taleemerp.app.ui.admin.METHODS_WITH_REFERENCE
import store.taleemerp.app.ui.admin.money
import store.taleemerp.core.network.ApiClient
import store.taleemerp.core.network.PaymentsPage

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
