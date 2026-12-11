package store.taleemerp.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import store.taleemerp.core.util.Phone

class PhoneTest {
    @Test fun pakistaniMobilesBecomeInternational() {
        assertEquals("923001234567", Phone.international("0300-1234567"))
        assertEquals("923001234567", Phone.international("+92 300 1234567"))
        assertEquals("923001234567", Phone.international("923001234567"))
        assertEquals("923001234567", Phone.international("3001234567"))
        assertNull(Phone.international("042-35761234")) // landline: no WhatsApp
        assertNull(Phone.international(null))
    }

    @Test fun linksForCallAndWhatsApp() {
        assertEquals("tel:0300-1234567".filter { it != '-' }, Phone.dialUri("0300-1234567"))
        assertEquals("https://wa.me/923001234567?text=Fee%20reminder", Phone.whatsAppUrl("0300-1234567", "Fee reminder"))
        assertNull(Phone.whatsAppUrl("12"))
    }
}
