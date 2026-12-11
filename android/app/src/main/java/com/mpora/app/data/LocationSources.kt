package com.mpora.app.data

import android.annotation.SuppressLint
import android.content.Context
import android.os.Looper
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlin.math.max
import kotlin.random.Random

interface LocationSource {
    fun fixes(): Flow<GpsFix>
}

/** Real GPS through the Fused Location Provider. Requires location permission. */
class RealLocationSource(private val context: Context) : LocationSource {
    @SuppressLint("MissingPermission")
    override fun fixes(): Flow<GpsFix> = callbackFlow {
        val client = LocationServices.getFusedLocationProviderClient(context)
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1000L)
            .setMinUpdateIntervalMillis(500L)
            .build()
        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.locations.forEach { l ->
                    trySend(
                        GpsFix(
                            lat = l.latitude,
                            lon = l.longitude,
                            speedKmh = if (l.hasSpeed()) l.speed * 3.6 else 0.0,
                            accuracyM = if (l.hasAccuracy()) l.accuracy else 50f,
                            timeMs = l.time,
                        ),
                    )
                }
            }
        }
        client.requestLocationUpdates(request, callback, Looper.getMainLooper())
        awaitClose { client.removeLocationUpdates(callback) }
    }
}

/**
 * Scripted drive along a real route in Mbarara so the whole app can be demonstrated and tested
 * without moving: safe, warning and violation zones, plus a patch of poor GPS accuracy.
 */
class MockLocationSource : LocationSource {
    private data class Zone(val from: Double, val to: Double, val limit: Int, val targetKmh: Double)

    private val route = MockRoute.points
    private val zones = listOf(
        Zone(0.00, 0.20, 30, 24.0),  // town centre, safe
        Zone(0.20, 0.35, 30, 36.0),  // warning
        Zone(0.35, 0.55, 50, 44.0),  // safe
        Zone(0.55, 0.70, 50, 53.0),  // warning
        Zone(0.70, 0.85, 50, 68.0),  // violation
        Zone(0.85, 1.00, 30, 45.0),  // school zone, violation
    )
    private val cum: List<Double> = buildList {
        add(0.0)
        for (i in 1 until route.size) {
            add(last() + haversineM(route[i - 1].first, route[i - 1].second, route[i].first, route[i].second))
        }
    }

    private fun pointAt(d: Double): Pair<Double, Double> {
        var i = 1
        while (i < cum.size - 1 && cum[i] < d) i++
        val seg = cum[i] - cum[i - 1]
        val t = if (seg > 0) ((d - cum[i - 1]) / seg).coerceIn(0.0, 1.0) else 0.0
        val (la1, lo1) = route[i - 1]
        val (la2, lo2) = route[i]
        return (la1 + (la2 - la1) * t) to (lo1 + (lo2 - lo1) * t)
    }

    override fun fixes(): Flow<GpsFix> = flow {
        val total = cum.last()
        var dist = 0.0
        var speed = 0.0
        while (true) {
            val along = dist % total
            val frac = along / total
            val zone = zones.first { frac >= it.from && frac < it.to || it.to >= 1.0 && frac >= it.from }
            speed = max(0.0, speed + (zone.targetKmh - speed) * 0.35 + Random.nextDouble(-0.8, 0.8))
            dist += speed / 3.6
            val (lat, lon) = pointAt(dist % total)
            val poorPatch = frac in 0.45..0.55
            val accuracy = if (poorPatch) Random.nextDouble(30.0, 42.0) else Random.nextDouble(4.0, 9.0)
            emit(
                GpsFix(
                    lat = lat, lon = lon, speedKmh = speed, accuracyM = accuracy.toFloat(),
                    timeMs = System.currentTimeMillis(), limitKmh = zone.limit,
                    roadName = MockRoute.roadAt(dist % total),
                ),
            )
            delay(1000)
        }
    }
}
