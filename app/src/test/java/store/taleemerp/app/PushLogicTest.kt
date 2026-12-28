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
        assertEquals("homework", OpenRequest.screenFor("reminder"))
    }

    @Test
    fun channelsMatchTheServer() {
        // Same ids as PushService::CHANNELS on the server.
        assertEquals("diary", Notifier.channelFor("diary"))
        assertEquals("notices", Notifier.channelFor("notice"))
        assertEquals("results", Notifier.channelFor("result"))
        assertEquals("reminder_alerts", Notifier.channelFor("reminder"))
        assertEquals("school_alerts", Notifier.channelFor("institution"))
    }

    /** Whatever the school sends shows as a banner over other apps; only "sent when back online" is quiet. */
    @Test
    fun everythingFromTheSchoolMakesABanner() {
        val kinds = listOf("homework", "diary", "notice", "result", "fees", "attendance", "chat", "reminder", "security", "something-new", null)
        kinds.forEach { assertEquals("$it", true, Notifier.channelFor(it) in Notifier.bannerChannels()) }
        assertEquals(true, "app_update" in Notifier.bannerChannels())
        assertEquals("what could make no banner is gone", emptyList<String>(), kinds.map(Notifier::channelFor).filter { it in Notifier.OLD })
        assertEquals(listOf(true, true, false), listOf("vivo", "Xiaomi", "Google").map(Notifier::hidesBanners))
    }

    @Test
    fun theReasonPushesAreOffIsExplainedHonestly() {
        assertEquals(PushProblem.NotInBuild, pushProblem(false, PushStatus(true, true), true))
        assertEquals(PushProblem.PermissionOff, pushProblem(true, PushStatus(true, true), false))
        assertEquals(PushProblem.ServerNotSetUp, pushProblem(true, PushStatus(false, false), true))
        assertNull(pushProblem(true, PushStatus(true, true), true))
        assertNull(pushProblem(true, null, true)) // profile not loaded yet: no warning
    }

    @Test
    fun reminderTimesReadNaturally() {
        assertEquals("8:00 PM", store.taleemerp.app.ui.profile.clock("20:00"))
        assertEquals("6:30 AM", store.taleemerp.app.ui.profile.clock("06:30"))
        assertEquals("12:00 PM", store.taleemerp.app.ui.profile.clock("12:00"))
        assertEquals("12:15 AM", store.taleemerp.app.ui.profile.clock("00:15"))
    }

    @Test
    fun olderServersStillParse() {
        // A school server without Phase 5 sends no preferences/reminders: defaults apply (reminders hidden).
        val me = store.taleemerp.core.network.ApiClient.json.decodeFromString(store.taleemerp.core.network.ReminderTimes.serializer(), "{}")
        assertEquals(false, me.evening)
        val p = store.taleemerp.core.network.ApiClient.json.decodeFromString(store.taleemerp.core.network.Preferences.serializer(), "{\"reminders_evening\":false}")
        assertEquals(false, p.remindersEvening)
        assertEquals(true, p.remindersMorning)
    }

    @Test fun chat_push_opens_messages_and_times_read_on_old_phones() {
        assertEquals("messages", store.taleemerp.app.push.OpenRequest.screenFor("chat"))
        val d = store.taleemerp.app.ui.chat.ChatTime.parse("2026-12-11T13:55:00+05:00")!!
        assertEquals("1:55 pm", store.taleemerp.app.ui.chat.ChatTime.short("2026-12-11T13:55:00+05:00", d))
        assertEquals("1:55 pm", store.taleemerp.app.ui.chat.ChatTime.short("2026-12-11T08:55:00.000000Z", d))
        assertEquals("8 Dec", store.taleemerp.app.ui.chat.ChatTime.short("2026-12-08T10:00:00+05:00", d))
    }
}
