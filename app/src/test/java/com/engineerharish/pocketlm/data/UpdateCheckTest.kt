package com.engineerharish.pocketlm.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckTest {
    @Test fun newerVersionIsDetected() {
        assertTrue(UpdateCheck.isNewer("v0.4.0", "0.3.0"))
        assertTrue(UpdateCheck.isNewer("v1.0.0", "0.9.9"))
        assertTrue(UpdateCheck.isNewer("0.3.1", "0.3.0"))
    }

    @Test fun sameOrOlderIsNotNewer() {
        assertFalse(UpdateCheck.isNewer("v0.3.0", "0.3.0"))
        assertFalse(UpdateCheck.isNewer("v0.2.9", "0.3.0"))
    }
}
