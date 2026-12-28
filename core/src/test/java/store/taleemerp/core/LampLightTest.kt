package store.taleemerp.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import store.taleemerp.core.designsystem.LampLight

/** The light on the owner's home: soft, never dark again, and with an end. */
class LampLightTest {
    @Test
    fun it_comes_on_breathes_softly_and_stays_on() {
        val all = (0..(LampLight.LENGTH + 1_000f).toInt() step 16).map { LampLight.strengthAt(it.toFloat()) }
        assertTrue("dim at first", all.first() < 0.3f)
        assertEquals("on", 1f, LampLight.strengthAt(LampLight.ON), 0.01f)
        assertEquals("the middle of a breath", 0.6f, LampLight.strengthAt(LampLight.ON + LampLight.BREATH / 2), 0.01f)
        assertEquals("it ends on", 1f, all.last(), 0.001f)
        assertTrue("no jumps", all.zipWithNext().all { (a, b) -> kotlin.math.abs(a - b) < 0.09f })
        assertTrue(all.all { it in 0f..1.001f })
    }

    @Test
    fun one_that_was_lit_before_is_not_switched_on_again() = assertEquals(1f, LampLight(lit = true).strength, 0.001f)
}
