package store.taleemerp.app

import kotlinx.serialization.json.JsonArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import store.taleemerp.app.ui.admin.AdmissionDraft
import store.taleemerp.app.ui.admin.feesFor
import store.taleemerp.core.network.AdmissionClass
import store.taleemerp.core.network.AdmissionFeeHead
import store.taleemerp.core.network.AdmissionForm
import store.taleemerp.core.network.AdmissionSection
import store.taleemerp.core.network.AdmissionSession
import store.taleemerp.core.network.AdmissionUsage
import store.taleemerp.core.network.ApiClient

class AdmissionTest {
    private val json = """
        {"session":{"id":4,"name":"2026-27"},
         "classes":[{"id":2,"name":"Class 1","level":1,"sections":[{"id":3,"name":"A","capacity":null}]}],
         "feeHeads":[{"id":1,"name":"Tuition fee","code":"tuition","frequency":"monthly"},{"id":2,"name":"Admission fee","code":"admission","frequency":"once"}],
         "classDefaults":{"2":{"1":3000.0,"2":0}},
         "settings":{"admission_prefix":"ADM-","require_b_form":false,"require_photo":true},
         "usage":{"used":120,"limit":150},"family":null,"student":null,"canSeeMedical":false}
    """.trimIndent()

    @Test
    fun readsTheWebsiteFormAndFillsFeesFromTheClass() {
        val f = ApiClient.json.decodeFromString(AdmissionForm.serializer(), json)
        assertEquals("2026-27", f.session?.name)
        assertTrue(f.settings.requirePhoto)
        assertFalse(f.full)
        val fees = feesFor(f, 2)
        assertEquals(listOf(true, false), fees.map { it.charge }) // a 0 amount is not charged
        assertEquals("3000", fees[0].amount)
        assertTrue(fees[0].monthly)
        // The website sends [] when no class has a fee structure.
        assertTrue(f.copy(classDefaults = JsonArray(emptyList())).defaultsFor(2).isEmpty())
        assertTrue(f.copy(usage = AdmissionUsage(150, 150)).full)
    }

    @Test
    fun sendsTheWebsiteFieldNames() {
        val form = AdmissionForm(AdmissionSession(4, "2026-27"), listOf(AdmissionClass(2, "Class 1", listOf(AdmissionSection(3, "A")))), listOf(AdmissionFeeHead(1, "Tuition fee", frequency = "monthly")))
        val d = AdmissionDraft(
            name = " Hamza ", sectionId = 3, admissionDate = "2026-12-12", fatherName = "Tariq", fatherPhone = "0301 2223334",
            motherNa = true, guardianName = "Bushra", guardianRelation = "Aunt", guardianPhone = "0301 2223335",
            fees = feesFor(form, 2).map { it.copy(charge = true, amount = "2500") },
        )
        val m = d.fields(form, confirmDuplicate = false)
        assertEquals("Hamza", m["name"])
        assertEquals("4", m["session_id"])
        assertEquals("3", m["section_id"])
        assertEquals("Tariq", m["father[name]"])
        assertEquals("1", m["mother[not_available]"])
        assertNull(m["mother[name]"])
        assertEquals("Aunt", m["guardian[relation_detail]"])
        assertEquals("1", m["fees[0][fee_head_id]"])
        assertEquals("2500", m["fees[0][amount]"])
        assertNull(m["date_of_birth"]) // left empty: not sent
        assertNull(m["confirm_duplicate"])
        assertEquals("1", d.fields(form, confirmDuplicate = true)["confirm_duplicate"])
        // Guardian fields only when a parent is not available.
        assertNull(d.copy(motherNa = false).fields(form, false)["guardian[name]"])
    }
}
