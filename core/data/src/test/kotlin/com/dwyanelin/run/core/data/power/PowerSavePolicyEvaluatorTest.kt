package com.dwyanelin.run.core.data.power

import com.dwyanelin.run.core.domain.model.PowerSaveLocationImpact
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class PowerSavePolicyEvaluatorTest {
    @Test
    fun `maps system power save mode to screen-off location impact`() {
        assertEquals(
            PowerSaveLocationImpact.NONE,
            PowerSavePolicyEvaluator.evaluate(isPowerSaveMode = false)
        )
        assertEquals(
            PowerSaveLocationImpact.SCREEN_OFF_RESTRICTED,
            PowerSavePolicyEvaluator.evaluate(isPowerSaveMode = true)
        )
    }
}
