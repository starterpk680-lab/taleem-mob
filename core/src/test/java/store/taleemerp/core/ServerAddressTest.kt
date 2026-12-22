package store.taleemerp.core

import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import store.taleemerp.core.network.ServerAddress

class ServerAddressTest {
    private class Memory(var value: String? = null) : ServerAddress.Store {
        override fun load() = value
        override fun save(value: String?) { this.value = value }
    }

    private val old = "https://taleemerp.net/"

    @Test fun nothing_changes_until_the_server_says_it_moved() {
        val a = ServerAddress(old, Memory())
        assertFalse(a.moved)
        val url = "https://taleemerp.net/api/v1/me".toHttpUrl()
        assertEquals(url, a.rewrite(url))
        assertEquals(old, a.current)
    }

    @Test fun follows_the_new_address_and_remembers_it() {
        val mem = Memory()
        val a = ServerAddress(old, mem)
        assertTrue(a.learn("https://taleemerp.net/api/v1/me".toHttpUrl(), "https://newschoolerp.pk/"))
        assertEquals("https://newschoolerp.pk/api/v1/me?x=1", a.rewrite("https://taleemerp.net/api/v1/me?x=1".toHttpUrl()).toString())
        assertEquals("https://newschoolerp.pk/downloads/a.apk", a.rewrite("https://www.taleemerp.net/downloads/a.apk".toHttpUrl()).toString())
        assertEquals("https://newschoolerp.pk/", mem.value)

        // Next app start uses the saved address straight away.
        val again = ServerAddress(old, mem)
        assertTrue(again.moved)
        assertEquals("https://newschoolerp.pk/", again.current)
    }

    @Test fun other_websites_are_left_alone() {
        val a = ServerAddress(old, Memory("https://newschoolerp.pk/"))
        val other = "https://maps.example.com/tile.png".toHttpUrl()
        assertEquals(other, a.rewrite(other))
    }

    @Test fun ignores_untrusted_or_unsafe_answers() {
        val mem = Memory()
        val a = ServerAddress(old, mem)
        // Not over HTTPS.
        assertFalse(a.learn("http://taleemerp.net/api/v1/me".toHttpUrl(), "https://evil.example/"))
        // From some other website.
        assertFalse(a.learn("https://evil.example/x".toHttpUrl(), "https://evil.example/"))
        // Pointing to a non-HTTPS address, or rubbish.
        assertFalse(a.learn("https://taleemerp.net/api".toHttpUrl(), "http://newschoolerp.pk/"))
        assertFalse(a.learn("https://taleemerp.net/api".toHttpUrl(), "not a url"))
        assertFalse(a.moved)
        assertNull(mem.value)
        // A saved non-HTTPS address is not used either.
        assertFalse(ServerAddress(old, Memory("http://newschoolerp.pk/")).moved)
    }

    @Test fun can_move_again_and_back() {
        val mem = Memory()
        val a = ServerAddress(old, mem)
        a.learn("https://taleemerp.net/api".toHttpUrl(), "https://second.pk")
        // The new server announces a further move.
        assertTrue(a.learn("https://second.pk/api".toHttpUrl(), "https://third.pk/"))
        assertEquals("https://third.pk/", a.current)
        // Same address again: nothing to do.
        assertFalse(a.learn("https://third.pk/api".toHttpUrl(), "https://third.pk/"))
        // Back to the built-in address.
        assertTrue(a.learn("https://third.pk/api".toHttpUrl(), "https://taleemerp.net/"))
        assertFalse(a.moved)
        assertNull(mem.value)
    }

    @Test fun a_phone_that_already_followed_the_move_keeps_working_when_the_app_starts_on_the_new_address() {
        // Learned taleemerp.net from the old .store build, then updated to a build that starts on .net.
        val mem = Memory().apply { save("https://taleemerp.net/") }
        val a = ServerAddress("https://taleemerp.net/", mem)
        assertEquals("https://taleemerp.net/", a.current)
        assertFalse("nothing left to rewrite", a.moved)
        val url = "https://taleemerp.net/api/v1/me".toHttpUrl()
        assertEquals(url, a.rewrite(url))
    }
}
