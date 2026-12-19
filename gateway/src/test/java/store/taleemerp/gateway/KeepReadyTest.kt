package store.taleemerp.gateway

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KeepReadyTest {
    @Test fun knows_the_phone_makers_that_have_their_own_auto_start_screen() {
        assertEquals("transsion", MakerSettings.group("TECNO"))
        assertEquals("transsion", MakerSettings.group(" Infinix "))
        assertEquals("xiaomi", MakerSettings.group("Redmi"))
        assertEquals("oppo", MakerSettings.group("realme"))
        assertEquals("vivo", MakerSettings.group("vivo"))
        assertNull(MakerSettings.group("Google"))
        assertTrue(MakerSettings.candidates("Xiaomi").first().second.contains("AutoStart"))
        assertTrue(MakerSettings.candidates("Pixel").isEmpty())
    }

    @Test fun lists_every_step_and_ticks_what_is_done() {
        val tecno = readySteps("TECNO", batteryFree = true, notifications = false, wakeReady = true, wakeProblem = null, autostartDone = false, lockedDone = true)
        assertEquals(6, tecno.size)
        assertEquals(listOf(true, true, false, false, true, true), tecno.map { it.done })
        assertTrue(tecno[3].title.startsWith("TECNO / Infinix / itel"))
        assertEquals("Open settings", tecno[3].action)
        assertTrue(tecno[3].onMark != null) // Android cannot check auto-start; the person ticks it
        assertNull(tecno[0].action) // already done: no button

        // A plain Android phone has no maker screen; a wake-up problem is explained.
        val pixel = readySteps("Google", batteryFree = false, notifications = true, wakeReady = false, wakeProblem = "The website cannot wake phones yet.", autostartDone = false, lockedDone = false)
        assertEquals(5, pixel.size)
        assertEquals("Allow", pixel[0].action)

        // Data Saver blocks the app in the background: the step is open with an "Allow" button.
        val saver = readySteps("Google", batteryFree = true, notifications = true, wakeReady = true, wakeProblem = null, autostartDone = false, lockedDone = true, backgroundData = false)
        assertEquals("Background internet", saver[1].title)
        assertFalse(saver[1].done)
        assertEquals("Allow", saver[1].action)
        assertFalse(pixel.last().done)
        assertEquals("The website cannot wake phones yet.", pixel.last().body)
    }
}
