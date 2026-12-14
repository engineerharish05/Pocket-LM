package com.engineerharish.pocketlm.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SkillsTest {
    @Test fun simpleSum() {
        assertEquals("2+3 = 5", Skills.calculate("what is 2+3?"))
    }

    @Test fun bracketsWork() {
        assertEquals("12*(3+4) = 84", Skills.calculate("what is 12*(3+4)?"))
    }

    @Test fun datesAndRangesAreNotSums() {
        assertNull(Skills.calculate("I was born on 2004-05-13"))
        assertNull(Skills.calculate("read pages 2-3"))
    }

    @Test fun plainTextHasNoSum() {
        assertNull(Skills.calculate("hello there"))
    }
}
