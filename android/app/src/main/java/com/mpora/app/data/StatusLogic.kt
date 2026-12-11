package com.mpora.app.data

import kotlin.math.roundToInt

/**
 * Colour/alert thresholds.
 *  - SAFE: more than [APPROACH_MARGIN] km/h under the limit
 *  - WARNING: within [APPROACH_MARGIN] km/h of the limit, or up to [VIOLATION_MARGIN] km/h over
 *  - VIOLATION: more than [VIOLATION_MARGIN] km/h over the limit
 */
object StatusLogic {
    const val APPROACH_MARGIN = 3
    const val VIOLATION_MARGIN = 10

    fun status(speedKmh: Double, limitKmh: Int): SpeedStatus = when {
        speedKmh > limitKmh + VIOLATION_MARGIN -> SpeedStatus.VIOLATION
        speedKmh >= limitKmh - APPROACH_MARGIN -> SpeedStatus.WARNING
        else -> SpeedStatus.SAFE
    }

    fun diff(speedKmh: Double, limitKmh: Int): Int = speedKmh.roundToInt() - limitKmh

    fun quality(accuracyM: Float?): GpsQuality = when {
        accuracyM == null -> GpsQuality.NONE
        accuracyM <= 10f -> GpsQuality.GOOD
        accuracyM <= 25f -> GpsQuality.FAIR
        else -> GpsQuality.POOR
    }
}
