package com.mpora.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.mapbox.geojson.Point
import com.mpora.app.BuildConfig
import com.mapbox.maps.CameraOptions
import com.mapbox.maps.MapView
import com.mapbox.maps.Style
import com.mapbox.maps.plugin.animation.MapAnimationOptions.Companion.mapAnimationOptions
import com.mapbox.maps.plugin.animation.easeTo
import com.mapbox.maps.plugin.annotation.annotations
import com.mapbox.maps.plugin.annotation.generated.CircleAnnotationManager
import com.mapbox.maps.plugin.annotation.generated.CircleAnnotationOptions
import com.mapbox.maps.plugin.annotation.generated.createCircleAnnotationManager

/** Live map that follows the vehicle (real or mock GPS) and marks where violations happened. */
@Composable
fun MapScreen(state: DriveUiState) {
    if (BuildConfig.MAPBOX_PUBLIC_TOKEN.isBlank()) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(
                "Map needs a Mapbox public token.\nAdd MAPBOX_PUBLIC_TOKEN to android/local.properties and rebuild.",
                color = MporaColors.Muted, textAlign = TextAlign.Center,
            )
        }
        return
    }
    var mapView by remember { mutableStateOf<MapView?>(null) }
    var manager by remember { mutableStateOf<CircleAnnotationManager?>(null) }

    Box(Modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                MapView(ctx).also { v ->
                    v.mapboxMap.setCamera(
                        CameraOptions.Builder().center(Point.fromLngLat(30.6545, -0.6072)).zoom(13.0).build(),
                    )
                    v.mapboxMap.loadStyle(Style.MAPBOX_STREETS) {
                        manager = v.annotations.createCircleAnnotationManager()
                    }
                    mapView = v
                }
            },
        )
        androidx.compose.foundation.layout.Column(Modifier.align(Alignment.TopStart).padding(12.dp)) {
            GpsAccuracyChip(state.quality, state.fix?.accuracyM)
            androidx.compose.foundation.layout.Spacer(Modifier.height(8.dp))
            androidx.compose.material3.Surface(
                shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                color = MporaColors.Bg, shadowElevation = 4.dp,
            ) {
                RoadNameLabel(state.roadName, state.driving, Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
            }
        }
    }

    LaunchedEffect(state.fix, state.violationPoints, manager) {
        val m = manager ?: return@LaunchedEffect
        val fix = state.fix
        m.deleteAll()
        state.violationPoints.forEach { (lat, lon) ->
            m.create(
                CircleAnnotationOptions()
                    .withPoint(Point.fromLngLat(lon, lat))
                    .withCircleRadius(7.0)
                    .withCircleColor(MporaColors.Violation.toArgb())
                    .withCircleOpacity(0.8),
            )
        }
        if (fix != null) {
            val p = Point.fromLngLat(fix.lon, fix.lat)
            // Accuracy halo, then the vehicle dot in the current status colour.
            m.create(
                CircleAnnotationOptions().withPoint(p)
                    .withCircleRadius(18.0)
                    .withCircleColor(state.status.color().toArgb())
                    .withCircleOpacity(0.25),
            )
            m.create(
                CircleAnnotationOptions().withPoint(p)
                    .withCircleRadius(9.0)
                    .withCircleColor(state.status.color().toArgb())
                    .withCircleStrokeColor(0xFFFFFFFF.toInt())
                    .withCircleStrokeWidth(2.5),
            )
            mapView?.mapboxMap?.easeTo(
                CameraOptions.Builder().center(p).zoom(15.5).build(),
                mapAnimationOptions { duration(900L) },
            )
        }
    }
}
