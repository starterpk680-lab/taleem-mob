package store.taleemerp.gateway

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LoopPauseTest {
    @Test fun a_wake_up_ends_a_long_pause_at_once() = runBlocking {
        val pause = LoopPause()
        val started = System.currentTimeMillis()
        val napping = async { pause.nap(30_000L) }
        delay(100)
        pause.kick()
        assertTrue("ended by the wake-up", napping.await())
        assertTrue("well before 30 s", System.currentTimeMillis() - started < 5_000L)
    }

    @Test fun without_a_wake_up_the_pause_runs_its_time() = runBlocking {
        val pause = LoopPause()
        val started = System.currentTimeMillis()
        assertFalse(pause.nap(200L))
        assertTrue(System.currentTimeMillis() - started >= 190L)
    }

    @Test fun a_wake_up_between_pauses_is_kept_for_the_next_one() = runBlocking {
        val pause = LoopPause()
        pause.kick()
        pause.kick() // two wake-ups: one kick is enough
        val started = System.currentTimeMillis()
        assertTrue(pause.nap(30_000L))
        assertTrue(System.currentTimeMillis() - started < 1_000L)
        assertFalse("only one was kept", pause.nap(100L))
    }

    @Test fun waiting_for_internet_also_ends_on_a_wake_up() = runBlocking {
        val pause = LoopPause()
        val never = CompletableDeferred<Unit>()
        val waiting = async { pause.napWhile { never.await() } }
        delay(100)
        pause.kick()
        assertTrue(waiting.await())
        // And when the wait finishes by itself, it is not counted as a wake-up.
        assertEquals(false, pause.napWhile { delay(50) })
    }
}
