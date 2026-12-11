package com.mpora.app.data

import com.mpora.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Name of the road under a position, read from the Mapbox Streets road layer (Tilequery API).
 * Needs a connection, so the app keeps showing the last known name when offline.
 * Returns "Unnamed road" where the map has a road without a name, and null if nothing is found.
 */
object RoadNames {
    const val UNNAMED = "Unnamed road"

    suspend fun lookup(lat: Double, lon: Double): String? {
        val token = BuildConfig.MAPBOX_PUBLIC_TOKEN
        if (token.isBlank()) return null
        return withContext(Dispatchers.IO) {
            runCatching {
                val url = URL(
                    "https://api.mapbox.com/v4/mapbox.mapbox-streets-v8/tilequery/$lon,$lat.json" +
                        "?layers=road&radius=30&limit=10&dedupe=true&access_token=$token",
                )
                val c = url.openConnection() as HttpURLConnection
                c.connectTimeout = 4000
                c.readTimeout = 4000
                try {
                    if (c.responseCode != 200) return@runCatching null
                    val body = c.inputStream.bufferedReader().use { it.readText() }
                    val feats = JSONObject(body).optJSONArray("features") ?: return@runCatching null
                    val roads = (0 until feats.length()).map { feats.getJSONObject(it).getJSONObject("properties") }
                    // Nearest road that has a name; ignore footpaths and similar.
                    roads
                        .filter { it.optString("name").isNotBlank() && it.optString("class") !in NON_ROAD }
                        .minByOrNull { it.optJSONObject("tilequery")?.optDouble("distance", 99.0) ?: 99.0 }
                        ?.getString("name")
                        ?: if (roads.any { it.optString("class") !in NON_ROAD }) UNNAMED else null
                } finally {
                    c.disconnect()
                }
            }.getOrNull()
        }
    }

    private val NON_ROAD = setOf("path", "pedestrian", "ferry", "golf", "track")
}
