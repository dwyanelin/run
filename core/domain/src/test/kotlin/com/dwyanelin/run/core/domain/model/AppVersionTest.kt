package com.dwyanelin.run.core.domain.model

import com.dwyanelin.run.core.domain.port.Clock
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AppVersionTest {
    @Test
    fun `rejects non-positive version code and blank version name`() {
        assertThrows(IllegalArgumentException::class.java) {
            AppVersion(code = 0, name = "1.0.0")
        }
        assertThrows(IllegalArgumentException::class.java) {
            AppVersion(code = -1, name = "1.0.0")
        }
        assertThrows(IllegalArgumentException::class.java) {
            AppVersion(code = 1, name = "   ")
        }
    }

    @Test
    fun `compares newer versions strictly by version code`() {
        val installed = AppVersion(code = 1, name = "1.0.1")
        val sameCode = AppVersion(code = 1, name = "1.0.1")
        val differentName = AppVersion(code = 1, name = "1.0.1-hotfix")
        val remote = AppVersion(code = 2, name = "1.0.2")

        assertTrue(remote.isNewerThan(installed))
        assertFalse(installed.isNewerThan(remote))
        assertFalse(sameCode.isNewerThan(installed))

        assertEquals(installed, installed)
        assertEquals(installed, sameCode)
        assertNotEquals(installed, differentName)
        assertNotEquals(installed, remote)
        assertFalse(installed.equals("not-a-version"))
        assertEquals(installed.hashCode(), sameCode.hashCode())
        assertEquals("1.0.1 (1)", installed.toString())
    }

    @Test
    fun `deterministic clock returns supplied timestamp`() {
        val clock = Clock { 1_700_000_000_000L }
        assertEquals(1_700_000_000_000L, clock.currentTimeMillis())
    }
}
