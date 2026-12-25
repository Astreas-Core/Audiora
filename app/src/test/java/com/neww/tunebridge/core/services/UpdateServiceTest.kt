package com.neww.tunebridge.core.services

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateServiceTest {

    @Test
    fun isNewerVersion_detectsHigherVersionsCorrectly() {
        assertTrue(UpdateService.isNewerVersion("v1.0.5", "1.0.4"))
        assertTrue(UpdateService.isNewerVersion("1.0.6", "1.0.5"))
        assertTrue(UpdateService.isNewerVersion("v1.0.10", "1.0.5"))
        assertTrue(UpdateService.isNewerVersion("v2.0.0", "1.0.9"))
    }

    @Test
    fun isNewerVersion_rejectsEqualOrOlderVersions() {
        assertFalse(UpdateService.isNewerVersion("v1.0.5", "1.0.5"))
        assertFalse(UpdateService.isNewerVersion("1.0.5", "1.0.5"))
        assertFalse(UpdateService.isNewerVersion("v1.0.4", "1.0.5"))
        assertFalse(UpdateService.isNewerVersion("v1.0.3", "1.0.5"))
        assertFalse(UpdateService.isNewerVersion("", "1.0.5"))
    }
}
