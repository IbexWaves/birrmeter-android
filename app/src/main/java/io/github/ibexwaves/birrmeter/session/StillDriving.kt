package io.github.ibexwaves.birrmeter.session

/** Hours a session runs before the app asks whether the driver is still driving. */
const val STILL_DRIVING_HOURS = 12L

private const val HOUR_MILLIS = 3_600_000L

/**
 * True when the "still driving?" prompt is due. The prompt is due once the session, or the last
 * answer to the prompt, is [STILL_DRIVING_HOURS] old. [answeredAt] is 0 when it was never answered,
 * and an answer older than the session is ignored.
 */
fun stillDrivingDue(startedAt: Long, answeredAt: Long, now: Long): Boolean =
    now - maxOf(startedAt, answeredAt) >= STILL_DRIVING_HOURS * HOUR_MILLIS
