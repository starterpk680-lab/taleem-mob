package store.taleemerp.core

import org.junit.Assert.assertEquals
import org.junit.Test
import store.taleemerp.core.util.LoginInput
import store.taleemerp.core.util.LoginInput.Kind

class LoginInputTest {
    @Test
    fun recognisesPakistaniMobileNumbers() {
        assertEquals(Kind.Phone, LoginInput.kind("03001234567"))
        assertEquals(Kind.Phone, LoginInput.kind("0300-1234567"))
        assertEquals(Kind.Phone, LoginInput.kind("+92 300 1234567"))
        assertEquals(Kind.Phone, LoginInput.kind("923001234567"))
    }

    @Test
    fun recognisesCnicAndOtherLogins() {
        assertEquals(Kind.Cnic, LoginInput.kind("35202-1234567-1"))
        assertEquals(Kind.Cnic, LoginInput.kind("3520212345671"))
        assertEquals(Kind.Email, LoginInput.kind("owner@school.pk"))
        assertEquals(Kind.Username, LoginInput.kind("sana"))
        assertEquals(Kind.Empty, LoginInput.kind("   "))
    }

    @Test
    fun phoneTabTurnsTypedNumberIntoLocalFormat() {
        assertEquals("03001234567", LoginInput.fromPhone("300 1234567"))
        assertEquals("03001234567", LoginInput.fromPhone("03001234567"))
        assertEquals("03001234567", LoginInput.fromPhone("923001234567"))
        assertEquals("", LoginInput.fromPhone(" "))
    }
}
