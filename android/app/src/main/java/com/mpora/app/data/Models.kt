package com.mpora.app.data

import org.json.JSONObject
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

enum class SpeedStatus { SAFE, WARNING, VIOLATION }

enum class GpsQuality { NONE, GOOD, FAIR, POOR }

/** One position/speed sample, from the real GPS or the mock source. */
data class GpsFix(
    val lat: Double,
    val lon: Double,
    val speedKmh: Double,
    val accuracyM: Float,
    val timeMs: Long,
    /** Only the mock source knows the limit; real fixes use the fallback limit. */
    val limitKmh: Int? = null,
    /** Known road name (mock route); real fixes get it from reverse geocoding. */
    val roadName: String? = null,
)

data class AppSettings(
    val mockGps: Boolean = false,
    val audioAlert: Boolean = true,
    val fallbackLimitKmh: Int = 50,
)

data class Lifetime(
    val trips: Int = 0,
    val distanceM: Double = 0.0,
    val maxKmh: Double = 0.0,
    val violations: Int = 0,
    val driveSec: Long = 0,
    val safeSec: Long = 0,
    val warnSec: Long = 0,
    val violSec: Long = 0,
)

data class Trip(
    val startMs: Long,
    val endMs: Long,
    val distanceM: Double,
    val maxKmh: Double,
    val avgKmh: Double,
    val violations: Int,
    val safeSec: Long,
    val warnSec: Long,
    val violSec: Long,
    val mock: Boolean,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("s", startMs).put("e", endMs).put("d", distanceM).put("m", maxKmh)
        .put("a", avgKmh).put("v", violations).put("ss", safeSec).put("ws", warnSec)
        .put("vs", violSec).put("mock", mock)

    companion object {
        fun fromJson(o: JSONObject) = Trip(
            startMs = o.getLong("s"), endMs = o.getLong("e"), distanceM = o.getDouble("d"),
            maxKmh = o.getDouble("m"), avgKmh = o.getDouble("a"), violations = o.getInt("v"),
            safeSec = o.getLong("ss"), warnSec = o.getLong("ws"), violSec = o.getLong("vs"),
            mock = o.optBoolean("mock", false),
        )
    }
}

/** Running totals while a drive is active. */
data class SessionStats(
    val startMs: Long = 0,
    val distanceM: Double = 0.0,
    val maxKmh: Double = 0.0,
    val speedSumSec: Double = 0.0,
    val driveSec: Double = 0.0,
    val safeSec: Double = 0.0,
    val warnSec: Double = 0.0,
    val violSec: Double = 0.0,
    val violations: Int = 0,
) {
    val avgKmh: Double get() = if (driveSec > 0) speedSumSec / driveSec else 0.0
}

enum class ReportReason(val label: String) {
    WRONG_LIMIT("Wrong limit shown"),
    NO_SIGN_OR_CHANGED("No sign / road changed"),
    OTHER("Other"),
}

fun haversineM(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val r = 6_371_000.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a = sin(dLat / 2) * sin(dLat / 2) +
        cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2) * sin(dLon / 2)
    return 2 * r * atan2(sqrt(a), sqrt(1 - a))
}
