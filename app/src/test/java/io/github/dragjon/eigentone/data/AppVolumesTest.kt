package io.github.dragjon.eigentone.data

import org.junit.Assert.assertEquals
import org.junit.Test

class AppVolumesTest {
    private val on = AppState(enabled = true)

    @Test fun sendsOnlyAppsTurnedDownInASteadyOrder() {
        val state = on.copy(appVolumes = mapOf("com.b" to 1.5, "com.a" to 0.25, "com.full" to 1.0))
        assertEquals("com.a=0.25,com.b=1.50", AppVolumes.spec(state))
    }

    @Test fun handsEveryAppBackWhileEigentoneIsOff() =
        assertEquals("", AppVolumes.spec(on.copy(enabled = false, appVolumes = mapOf("com.a" to 0.25))))

    @Test fun keepsToStepsWithinRange() {
        assertEquals(0.35, AppVolumes.clamp(0.34), 1e-9)
        assertEquals(0.0, AppVolumes.clamp(-1.0), 1e-9)
        assertEquals(2.0, AppVolumes.clamp(3.0), 1e-9)
    }

    @Test fun boostsInMillibels() {
        assertEquals(0, AppVolumes.boostMillibels(0.5))
        assertEquals(0, AppVolumes.boostMillibels(1.0))
        assertEquals(602, AppVolumes.boostMillibels(2.0))
        assertEquals(352, AppVolumes.boostMillibels(1.5))
    }
}
