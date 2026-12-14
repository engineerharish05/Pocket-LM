package com.engineerharish.pocketlm.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PhoneActionsTest {
    @Test fun timerCommand() {
        val a = PhoneActions.detect("set a timer for 10 minutes")
        assertNotNull(a)
        assertEquals("timer", a!!.kind)
        assertEquals(600, a.n1)
    }

    @Test fun shortTimerCommand() {
        assertEquals(30, PhoneActions.detect("timer 30 seconds")!!.n1)
    }

    @Test fun alarmCommand() {
        val a = PhoneActions.detect("set an alarm for 7:30 am")
        assertNotNull(a)
        assertEquals("alarm", a!!.kind)
        assertEquals(7, a.n1)
        assertEquals(30, a.n2)
    }

    @Test fun normalChatIsNotAnAction() {
        assertNull(PhoneActions.detect("I set an alarm yesterday but it did not ring at 7"))
        assertNull(PhoneActions.detect("Why does my alarm ring at 5 every day?"))
        assertNull(PhoneActions.detect("Explain how a timer 555 circuit works"))
    }
}
