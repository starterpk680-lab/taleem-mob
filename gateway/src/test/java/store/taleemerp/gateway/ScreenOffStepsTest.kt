package store.taleemerp.gateway

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenOffStepsTest {
    @Test fun picks_steps_for_the_phone_maker() {
        assertEquals("TECNO / Infinix / itel", ScreenOffSteps.forMaker("TECNO").first)
        assertEquals("TECNO / Infinix / itel", ScreenOffSteps.forMaker(" Infinix ").first)
        assertEquals("Xiaomi / Redmi / POCO", ScreenOffSteps.forMaker("Xiaomi").first)
        assertEquals("Samsung", ScreenOffSteps.forMaker("samsung").first)
        assertEquals("Your phone", ScreenOffSteps.forMaker("").first)
        assertTrue(ScreenOffSteps.forMaker("tecno").second.any { "Auto-start" in it })
    }
}
