package io.github.ibexwaves.birrmeter.session

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StillDrivingTest {
    private val hour = 3_600_000L

    @Test fun notDueBeforeTheLimit() {
        assertFalse(stillDrivingDue(startedAt = 0, answeredAt = 0, now = STILL_DRIVING_HOURS * hour - 1))
    }

    @Test fun dueAtTheLimit() {
        assertTrue(stillDrivingDue(startedAt = 0, answeredAt = 0, now = STILL_DRIVING_HOURS * hour))
    }

    @Test fun anAnswerRestartsTheCount() {
        val answered = 13 * hour
        assertFalse(stillDrivingDue(startedAt = 0, answeredAt = answered, now = answered + hour))
        assertTrue(stillDrivingDue(startedAt = 0, answeredAt = answered, now = answered + STILL_DRIVING_HOURS * hour))
    }

    @Test fun anAnswerFromBeforeTheSessionIsIgnored() {
        assertFalse(stillDrivingDue(startedAt = 20 * hour, answeredAt = hour, now = 25 * hour))
        assertTrue(stillDrivingDue(startedAt = 20 * hour, answeredAt = hour, now = 20 * hour + STILL_DRIVING_HOURS * hour))
    }
}
