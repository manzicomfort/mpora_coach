package com.mpora.app.data

import android.content.Context
import org.json.JSONObject
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max

/** Result of a limit lookup. [layer] is 1 (zone), 2 (road network) or 3 (fallback). */
data class LimitResult(
    val limitKmh: Int,
    val layer: Int,
    /** Short human explanation, e.g. "Built-up road (50)". */
    val reason: String,
    val roadName: String? = null,
)

/**
 * Offline speed-limit database, loaded from assets/speed_limits.json (built by tools/build_speed_db.py).
 *
 *  Layer 1: spatial zones (schools, hospitals, markets, places of worship): 30 km/h.
 *  Layer 2: road network. Uses the OSM maxspeed tag when present, otherwise the statutory rule:
 *           built-up 50 km/h, open road 80 km/h. Residential streets are always 50.
 *  Layer 3: conservative fallback when no zone or road is close enough.
 */
class SpeedLimitDb private constructor(
    private val rules: Rules,
    private val builtUp: List<BuiltUp>,
    private val zones: List<Zone>,
    private val roads: List<Road>,
) {
    data class Rules(val builtUpKmh: Int, val openRoadKmh: Int, val zoneKmh: Int, val fallbackKmh: Int)
    private data class BuiltUp(val lat: Double, val lon: Double, val radiusM: Double)
    private data class Zone(val lat: Double, val lon: Double, val radiusM: Double, val kind: String, val name: String)
    private class Road(val name: String, val cls: String, val maxspeed: Int?, val pts: DoubleArray)

    val zoneCount get() = zones.size
    val roadCount get() = roads.size

    // Grid index of road segments: cell -> packed (roadIndex, segmentIndex).
    private val grid = HashMap<Long, MutableList<Long>>()

    init {
        roads.forEachIndexed { ri, r ->
            for (si in 0 until r.pts.size / 2 - 1) {
                val la1 = r.pts[si * 2]; val lo1 = r.pts[si * 2 + 1]
                val la2 = r.pts[si * 2 + 2]; val lo2 = r.pts[si * 2 + 3]
                val packed = (ri.toLong() shl 20) or si.toLong()
                for (cy in cell(minOf(la1, la2))..cell(maxOf(la1, la2))) {
                    for (cx in cell(minOf(lo1, lo2))..cell(maxOf(lo1, lo2))) {
                        grid.getOrPut(key(cy, cx)) { mutableListOf() }.add(packed)
                    }
                }
            }
        }
    }

    fun lookup(lat: Double, lon: Double, accuracyM: Float = 10f): LimitResult {
        // Layer 1: zone override
        zones.firstOrNull { distM(lat, lon, it.lat, it.lon) <= it.radiusM }?.let {
            val label = when (it.kind) { "school" -> "School zone"; "hospital" -> "Hospital zone"; "market" -> "Market zone"; else -> "Place of worship" }
            val name = if (it.name.isNotBlank()) "$label: ${it.name}" else label
            return LimitResult(rules.zoneKmh, 1, "$name (${rules.zoneKmh})", nearestRoadName(lat, lon, accuracyM))
        }
        // Layer 2: nearest road within tolerance
        val maxDist = max(25.0, accuracyM.toDouble() * 1.5).coerceAtMost(60.0)
        val hit = nearestRoad(lat, lon, maxDist)
        if (hit != null) {
            val r = hit
            val inTown = builtUp.any { distM(lat, lon, it.lat, it.lon) <= it.radiusM }
            val residential = r.cls == "residential" || r.cls == "living_street"
            val (limit, why) = when {
                r.maxspeed != null -> r.maxspeed to "Posted on map (${r.maxspeed})"
                residential || inTown -> rules.builtUpKmh to "Built-up road (${rules.builtUpKmh})"
                else -> rules.openRoadKmh to "Open road (${rules.openRoadKmh})"
            }
            return LimitResult(limit, 2, why, r.name.ifBlank { null })
        }
        // Layer 3
        return LimitResult(rules.fallbackKmh, 3, "No mapped road nearby: conservative limit (${rules.fallbackKmh})")
    }

    private fun nearestRoadName(lat: Double, lon: Double, acc: Float): String? =
        nearestRoad(lat, lon, max(25.0, acc.toDouble() * 1.5).coerceAtMost(60.0))?.name?.ifBlank { null }

    private fun nearestRoad(lat: Double, lon: Double, maxDist: Double): Road? {
        val cy = cell(lat); val cx = cell(lon)
        var best: Road? = null
        var bestD = maxDist
        val seen = HashSet<Long>()
        for (dy in -1..1) for (dx in -1..1) {
            val list = grid[key(cy + dy, cx + dx)] ?: continue
            for (p in list) {
                if (!seen.add(p)) continue
                val r = roads[(p shr 20).toInt()]
                val si = (p and 0xFFFFF).toInt()
                val d = segDistM(lat, lon, r.pts[si * 2], r.pts[si * 2 + 1], r.pts[si * 2 + 2], r.pts[si * 2 + 3])
                if (d < bestD) { bestD = d; best = r }
            }
        }
        return best
    }

    companion object {
        private const val CELL = 0.005
        private fun cell(v: Double) = floor(v / CELL).toInt()
        private fun key(cy: Int, cx: Int) = (cy.toLong() shl 32) xor (cx.toLong() and 0xFFFFFFFFL)

        fun load(context: Context): SpeedLimitDb =
            parse(context.assets.open("speed_limits.json").bufferedReader().use { it.readText() })

        fun parse(json: String): SpeedLimitDb {
            val o = JSONObject(json)
            val m = o.getJSONObject("meta")
            val r = m.getJSONObject("rules")
            val rules = Rules(r.getInt("builtUpKmh"), r.getInt("openRoadKmh"), r.getInt("zoneKmh"), r.getInt("fallbackKmh"))
            val bu = m.optJSONArray("builtUp")?.let { a ->
                (0 until a.length()).map { a.getJSONObject(it) }.map { BuiltUp(it.getDouble("lat"), it.getDouble("lon"), it.getDouble("radiusM")) }
            } ?: emptyList()
            val za = o.getJSONArray("zones")
            val zones = (0 until za.length()).map {
                val z = za.getJSONArray(it)
                Zone(z.getDouble(0), z.getDouble(1), z.getDouble(2), z.getString(3), z.optString(4, ""))
            }
            val ra = o.getJSONArray("roads")
            val roads = (0 until ra.length()).map {
                val x = ra.getJSONObject(it)
                val p = x.getJSONArray("p")
                Road(
                    x.optString("n", ""), x.getString("c"),
                    if (x.isNull("m")) null else x.getInt("m"),
                    DoubleArray(p.length()) { i -> p.getDouble(i) },
                )
            }
            return SpeedLimitDb(rules, bu, zones, roads)
        }

        private fun distM(la1: Double, lo1: Double, la2: Double, lo2: Double): Double {
            val k = 111_320.0
            return hypot((la1 - la2) * k, (lo1 - lo2) * k * cos(Math.toRadians((la1 + la2) / 2)))
        }

        /** Distance from a point to a segment, in metres (local flat approximation). */
        private fun segDistM(la: Double, lo: Double, la1: Double, lo1: Double, la2: Double, lo2: Double): Double {
            val k = 111_320.0
            val c = cos(Math.toRadians(la))
            val px = (lo - lo1) * k * c; val py = (la - la1) * k
            val bx = (lo2 - lo1) * k * c; val by = (la2 - la1) * k
            val len2 = bx * bx + by * by
            val t = if (len2 == 0.0) 0.0 else ((px * bx + py * by) / len2).coerceIn(0.0, 1.0)
            return hypot(px - t * bx, py - t * by)
        }
    }
}
