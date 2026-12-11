package com.mpora.app.data

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

/**
 * Cloud sync through Firebase. If `google-services.json` is missing the app still works:
 * every call becomes a no-op and statistics stay on the device.
 *
 * Firestore's offline cache queues writes made without a connection and uploads them later.
 *
 * Collections:
 *  - events: anonymous hotspot data (no user id) read by the dashboard. type = violation | report
 *  - trips:  per-user trip summaries
 */
class Repository(context: Context) {
    private val appContext = context.applicationContext
    val isConfigured: Boolean = FirebaseApp.getApps(appContext).isNotEmpty()

    private val db get() = FirebaseFirestore.getInstance()
    private val auth get() = FirebaseAuth.getInstance()

    suspend fun ensureSignedIn() {
        if (!isConfigured) return
        runCatching {
            if (auth.currentUser == null) auth.signInAnonymously().await()
        }.onFailure { Log.w(TAG, "Anonymous sign-in failed (offline?)", it) }
    }

    fun logViolation(fix: GpsFix, limitKmh: Int, mock: Boolean) {
        if (!isConfigured) return
        db.collection("events").add(
            mapOf(
                "type" to "violation",
                "lat" to fix.lat, "lon" to fix.lon,
                "speedKmh" to fix.speedKmh, "limitKmh" to limitKmh,
                "mock" to mock, "ts" to Timestamp.now(),
            ),
        )
    }

    /** User says the limit shown here is incorrect. */
    fun submitReport(
        fix: GpsFix,
        shownLimitKmh: Int,
        reportedLimitKmh: Int?,
        reason: ReportReason,
        note: String,
        mock: Boolean,
    ) {
        if (!isConfigured) return
        db.collection("events").add(
            buildMap {
                put("type", "report")
                put("lat", fix.lat); put("lon", fix.lon)
                put("limitKmh", shownLimitKmh)
                if (reportedLimitKmh != null) put("reportedLimit", reportedLimitKmh)
                put("reason", reason.name)
                put("note", note.take(300))
                put("mock", mock)
                put("ts", Timestamp.now())
            },
        )
    }

    fun saveTrip(t: Trip) {
        if (!isConfigured) return
        val uid = auth.currentUser?.uid ?: return
        db.collection("mpora_trips").add(
            mapOf(
                "uid" to uid,
                "start" to Timestamp(t.startMs / 1000, 0), "end" to Timestamp(t.endMs / 1000, 0),
                "distanceM" to t.distanceM, "maxKmh" to t.maxKmh, "avgKmh" to t.avgKmh,
                "violations" to t.violations, "safeSec" to t.safeSec, "warnSec" to t.warnSec,
                "violSec" to t.violSec, "mock" to t.mock,
            ),
        )
    }

    private companion object {
        const val TAG = "MporaRepo"
    }
}
