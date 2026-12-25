package com.dwyanelin.run.core.domain.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PowerSaveLocationImpactTest {
    @Test
    fun `requires warning only when screen-off GPS is restricted`() {
        assertFalse(PowerSaveLocationImpact.NONE.requiresWarning)
        assertTrue(PowerSaveLocationImpact.SCREEN_OFF_RESTRICTED.requiresWarning)
        assertEquals(2, PowerSaveLocationImpact.entries.size)
        assertEquals(
            PowerSaveLocationImpact.SCREEN_OFF_RESTRICTED,
            PowerSaveLocationImpact.valueOf("SCREEN_OFF_RESTRICTED")
        )
    }
}
