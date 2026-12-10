package store.taleemerp.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import store.taleemerp.app.push.Notifier
import store.taleemerp.app.push.OpenRequest
import store.taleemerp.app.ui.notifications.PushProblem
import store.taleemerp.app.ui.notifications.pushProblem
import store.taleemerp.core.network.PushStatus

class PushLogicTest {
    @Test
    fun tappedNotificationsOpenTheRightScreen() {
        assertEquals("diary", OpenRequest.screenFor("diary"))
        assertEquals("homework", OpenRequest.screenFor("homework"))
        assertEquals("notices", OpenRequest.screenFor("notice"))
        assertEquals("results", OpenRequest.screenFor("result"))
        assertEquals("notifications", OpenRequest.screenFor("something-new"))
        assertEquals("notifications", OpenRequest.screenFor(null))
    }

    @Test
    fun channelsMatchTheServer() {
        // Same ids as PushService::CHANNELS on the server.
        assertEquals("diary", Notifier.channelFor("diary"))
        assertEquals("notices", Notifier.channelFor("notice"))
        assertEquals("results", Notifier.channelFor("result"))
        assertEquals("reminders", Notifier.channelFor("reminder"))
        assertEquals("general", Notifier.channelFor("institution"))
    }

    @Test
    fun theReasonPushesAreOffIsExplainedHonestly() {
        assertEquals(PushProblem.NotInBuild, pushProblem(false, PushStatus(true, true), true))
        assertEquals(PushProblem.PermissionOff, pushProblem(true, PushStatus(true, true), false))
        assertEquals(PushProblem.ServerNotSetUp, pushProblem(true, PushStatus(false, false), true))
        assertNull(pushProblem(true, PushStatus(true, true), true))
        assertNull(pushProblem(true, null, true)) // profile not loaded yet: no warning
    }
}
