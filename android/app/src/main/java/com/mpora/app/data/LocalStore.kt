package com.mpora.app.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import kotlin.math.max

private val Context.store by preferencesDataStore(name = "mpora")

/** Settings and driving statistics, stored on the device so they work offline. */
class LocalStore(private val context: Context) {
    private object K {
        val MOCK = booleanPreferencesKey("mock_gps")
        val AUDIO = booleanPreferencesKey("audio_alert")
        val FALLBACK = intPreferencesKey("fallback_limit")
        val TRIPS = intPreferencesKey("trips")
        val DIST = doublePreferencesKey("distance_m")
        val MAXS = doublePreferencesKey("max_kmh")
        val VIOL = intPreferencesKey("violations")
        val DRIVE = longPreferencesKey("drive_sec")
        val SAFE = longPreferencesKey("safe_sec")
        val WARN = longPreferencesKey("warn_sec")
        val VIOLT = longPreferencesKey("viol_sec")
        val HIST = stringPreferencesKey("history")
    }

    val settings: Flow<AppSettings> = context.store.data.map { p ->
        AppSettings(
            mockGps = p[K.MOCK] ?: false,
            audioAlert = p[K.AUDIO] ?: true,
            fallbackLimitKmh = p[K.FALLBACK] ?: 50,
        )
    }

    val lifetime: Flow<Lifetime> = context.store.data.map { p ->
        Lifetime(
            trips = p[K.TRIPS] ?: 0, distanceM = p[K.DIST] ?: 0.0, maxKmh = p[K.MAXS] ?: 0.0,
            violations = p[K.VIOL] ?: 0, driveSec = p[K.DRIVE] ?: 0, safeSec = p[K.SAFE] ?: 0,
            warnSec = p[K.WARN] ?: 0, violSec = p[K.VIOLT] ?: 0,
        )
    }

    val history: Flow<List<Trip>> = context.store.data.map { p -> parseHistory(p) }

    suspend fun setMockGps(v: Boolean) = context.store.edit { it[K.MOCK] = v }
    suspend fun setAudioAlert(v: Boolean) = context.store.edit { it[K.AUDIO] = v }
    suspend fun setFallbackLimit(v: Int) = context.store.edit { it[K.FALLBACK] = v }

    suspend fun addTrip(t: Trip) {
        context.store.edit { p ->
            p[K.TRIPS] = (p[K.TRIPS] ?: 0) + 1
            p[K.DIST] = (p[K.DIST] ?: 0.0) + t.distanceM
            p[K.MAXS] = max(p[K.MAXS] ?: 0.0, t.maxKmh)
            p[K.VIOL] = (p[K.VIOL] ?: 0) + t.violations
            p[K.DRIVE] = (p[K.DRIVE] ?: 0) + (t.safeSec + t.warnSec + t.violSec)
            p[K.SAFE] = (p[K.SAFE] ?: 0) + t.safeSec
            p[K.WARN] = (p[K.WARN] ?: 0) + t.warnSec
            p[K.VIOLT] = (p[K.VIOLT] ?: 0) + t.violSec
            val list = (listOf(t) + parseHistory(p)).take(MAX_HISTORY)
            p[K.HIST] = JSONArray().also { arr -> list.forEach { arr.put(it.toJson()) } }.toString()
        }
    }

    suspend fun clearStats() {
        context.store.edit { p ->
            listOf(K.TRIPS, K.VIOL).forEach { p.remove(it) }
            listOf(K.DIST, K.MAXS).forEach { p.remove(it) }
            listOf(K.DRIVE, K.SAFE, K.WARN, K.VIOLT).forEach { p.remove(it) }
            p.remove(K.HIST)
        }
    }

    private fun parseHistory(p: Preferences): List<Trip> {
        val raw = p[K.HIST] ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { Trip.fromJson(arr.getJSONObject(it)) }
        }.getOrDefault(emptyList())
    }

    private companion object {
        const val MAX_HISTORY = 30
    }
}
