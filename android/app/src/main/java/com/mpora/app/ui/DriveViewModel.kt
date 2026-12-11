package com.mpora.app.ui

import android.app.Application
import android.media.AudioManager
import android.media.ToneGenerator
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mpora.app.data.AppSettings
import com.mpora.app.data.GpsFix
import com.mpora.app.data.GpsQuality
import com.mpora.app.data.LocalStore
import com.mpora.app.data.Lifetime
import com.mpora.app.data.LocationSource
import com.mpora.app.data.MockLocationSource
import com.mpora.app.data.RealLocationSource
import com.mpora.app.data.RoadNames
import com.mpora.app.data.Repository
import com.mpora.app.data.ReportReason
import com.mpora.app.data.SessionStats
import com.mpora.app.data.SpeedLimitDb
import kotlinx.coroutines.Dispatchers
import com.mpora.app.data.SpeedStatus
import com.mpora.app.data.StatusLogic
import com.mpora.app.data.Trip
import com.mpora.app.data.haversineM
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.roundToInt

data class DriveUiState(
    val driving: Boolean = false,
    val fix: GpsFix? = null,
    val limitKmh: Int = 50,
    val status: SpeedStatus = SpeedStatus.SAFE,
    val quality: GpsQuality = GpsQuality.NONE,
    val session: SessionStats = SessionStats(),
    /** Where violations happened during this drive, shown on the map. */
    val violationPoints: List<Pair<Double, Double>> = emptyList(),
    val roadName: String? = null,
    /** Why this limit applies, e.g. "Layer 2: Built-up road (50)". */
    val limitReason: String? = null,
    val message: String? = null,
) {
    val speedKmh: Int get() = (fix?.speedKmh ?: 0.0).roundToInt()
}

class DriveViewModel(app: Application) : AndroidViewModel(app) {
    private val store = LocalStore(app)
    private val repo = Repository(app)

    val settings: StateFlow<AppSettings> = store.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())
    val lifetime: StateFlow<Lifetime> = store.lifetime
        .stateIn(viewModelScope, SharingStarted.Eagerly, Lifetime())
    val history: StateFlow<List<Trip>> = store.history
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _ui = MutableStateFlow(DriveUiState())
    val ui: StateFlow<DriveUiState> = _ui.asStateFlow()

    val cloudConfigured: Boolean get() = repo.isConfigured

    @Volatile private var limitDb: SpeedLimitDb? = null
    private val _dbStatus = MutableStateFlow("Loading offline speed-limit database...")
    val dbStatus: StateFlow<String> = _dbStatus.asStateFlow()

    private var job: Job? = null
    private var lastFixTime = 0L
    private var lastStatus = SpeedStatus.SAFE
    private var lookupLat = 0.0
    private var lookupLon = 0.0
    private var lookupTime = 0L
    private var lookupBusy = false
    private val tone: ToneGenerator? = runCatching { ToneGenerator(AudioManager.STREAM_ALARM, 90) }.getOrNull()

    init {
        viewModelScope.launch { repo.ensureSignedIn() }
        viewModelScope.launch(Dispatchers.Default) {
            runCatching { SpeedLimitDb.load(getApplication()) }
                .onSuccess { limitDb = it; _dbStatus.value = "Offline speed-limit database: ${it.roadCount} road segments, ${it.zoneCount} zones" }
                .onFailure { _dbStatus.value = "Offline speed-limit database missing: using the fallback limit" }
        }
        // Restart the GPS source if the mock toggle changes while driving.
        viewModelScope.launch {
            store.settings.map { it.mockGps }.distinctUntilChanged().collect {
                if (_ui.value.driving) startCollecting()
            }
        }
    }

    fun startDrive() {
        if (_ui.value.driving) return
        lastFixTime = 0L
        lastStatus = SpeedStatus.SAFE
        lookupTime = 0L
        _ui.value = DriveUiState(
            driving = true,
            limitKmh = settings.value.fallbackLimitKmh,
            session = SessionStats(startMs = System.currentTimeMillis()),
        )
        startCollecting()
    }

    fun stopDrive() {
        val s = _ui.value
        if (!s.driving) return
        job?.cancel()
        job = null
        val ss = s.session
        if (ss.driveSec >= 5) {
            val trip = Trip(
                startMs = ss.startMs, endMs = System.currentTimeMillis(),
                distanceM = ss.distanceM, maxKmh = ss.maxKmh, avgKmh = ss.avgKmh,
                violations = ss.violations, safeSec = ss.safeSec.toLong(),
                warnSec = ss.warnSec.toLong(), violSec = ss.violSec.toLong(),
                mock = settings.value.mockGps,
            )
            viewModelScope.launch { store.addTrip(trip) }
            repo.saveTrip(trip)
        }
        _ui.update { it.copy(driving = false, status = SpeedStatus.SAFE, message = "Drive saved") }
    }

    private fun startCollecting() {
        job?.cancel()
        val mock = settings.value.mockGps
        val source: LocationSource =
            if (mock) MockLocationSource() else RealLocationSource(getApplication())
        job = viewModelScope.launch {
            source.fixes()
                .catch { e -> _ui.update { it.copy(message = "GPS error: ${e.message}") } }
                .collect { onFix(it, mock) }
        }
    }

    private fun onFix(fix: GpsFix, mock: Boolean) {
        val lookup = if (fix.limitKmh == null) limitDb?.lookup(fix.lat, fix.lon, fix.accuracyM) else null
        val limit = when {
            fix.limitKmh != null -> fix.limitKmh
            lookup != null && lookup.layer < 3 -> lookup.limitKmh
            else -> settings.value.fallbackLimitKmh
        }
        val reason = when {
            fix.limitKmh != null -> "Mock route limit ($limit)"
            lookup != null && lookup.layer < 3 -> "Layer ${lookup.layer}: ${lookup.reason}"
            lookup != null -> "Layer 3: no mapped road nearby, fallback ($limit)"
            else -> "Fallback limit ($limit)"
        }
        val status = StatusLogic.status(fix.speedKmh, limit)
        val prev = _ui.value
        val dt = if (lastFixTime == 0L) 0.0 else ((fix.timeMs - lastFixTime) / 1000.0).coerceIn(0.0, 5.0)
        lastFixTime = fix.timeMs

        val old = prev.fix
        // Only count distance when the fix is accurate enough to trust.
        val step = if (old != null && fix.accuracyM <= 30f) haversineM(old.lat, old.lon, fix.lat, fix.lon) else 0.0
        val ss = prev.session
        val newSession = ss.copy(
            distanceM = ss.distanceM + if (step < 200) step else 0.0,
            maxKmh = max(ss.maxKmh, fix.speedKmh),
            speedSumSec = ss.speedSumSec + fix.speedKmh * dt,
            driveSec = ss.driveSec + dt,
            safeSec = ss.safeSec + if (status == SpeedStatus.SAFE) dt else 0.0,
            warnSec = ss.warnSec + if (status == SpeedStatus.WARNING) dt else 0.0,
            violSec = ss.violSec + if (status == SpeedStatus.VIOLATION) dt else 0.0,
        )

        var points = prev.violationPoints
        var session = newSession
        if (status == SpeedStatus.VIOLATION && lastStatus != SpeedStatus.VIOLATION) {
            session = session.copy(violations = session.violations + 1)
            points = points + (fix.lat to fix.lon)
            repo.logViolation(fix, limit, mock)
            if (settings.value.audioAlert) tone?.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 600)
        }
        lastStatus = status

        _ui.value = prev.copy(
            fix = fix, limitKmh = limit, status = status,
            quality = StatusLogic.quality(fix.accuracyM),
            session = session, violationPoints = points, message = null,
            roadName = fix.roadName ?: lookup?.roadName ?: prev.roadName,
            limitReason = reason,
        )
        // Online lookup only when the offline database has no name for this spot.
        if (fix.roadName == null && lookup?.roadName == null) maybeLookupRoad(fix)
    }

    /** Reverse-geocode the road name when we have moved ~80 m or 20 s have passed. */
    private fun maybeLookupRoad(fix: GpsFix) {
        val now = System.currentTimeMillis()
        val moved = if (lookupTime == 0L) Double.MAX_VALUE else haversineM(lookupLat, lookupLon, fix.lat, fix.lon)
        if (lookupBusy || (moved < 80 && now - lookupTime < 20_000)) return
        lookupBusy = true
        lookupLat = fix.lat; lookupLon = fix.lon; lookupTime = now
        viewModelScope.launch {
            val name = RoadNames.lookup(fix.lat, fix.lon)
            if (name != null) _ui.update { it.copy(roadName = name) }
            lookupBusy = false
        }
    }

    /** "The limit shown here is wrong." Stored for the hotspot dashboard. */
    fun submitReport(reportedLimit: Int?, reason: ReportReason, note: String): Boolean {
        val fix = _ui.value.fix ?: return false
        repo.submitReport(fix, _ui.value.limitKmh, reportedLimit, reason, note, settings.value.mockGps)
        _ui.update { it.copy(message = "Report sent. Thank you.") }
        return true
    }

    fun consumeMessage() = _ui.update { it.copy(message = null) }

    fun setMockGps(v: Boolean) = viewModelScope.launch { store.setMockGps(v) }
    fun setAudioAlert(v: Boolean) = viewModelScope.launch { store.setAudioAlert(v) }
    fun setFallbackLimit(v: Int) = viewModelScope.launch { store.setFallbackLimit(v) }
    fun clearStats() = viewModelScope.launch { store.clearStats() }

    override fun onCleared() {
        job?.cancel()
        tone?.release()
    }
}
