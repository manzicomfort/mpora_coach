package com.mpora.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mpora.app.data.Lifetime
import com.mpora.app.data.Trip
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun StatsScreen(lifetime: Lifetime, history: List<Trip>) {
    val total = (lifetime.safeSec + lifetime.warnSec + lifetime.violSec).coerceAtLeast(1)
    val safePct = lifetime.safeSec * 100 / total

    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("Your driving", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MporaColors.Text) }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("Trips", "${lifetime.trips}", Modifier.weight(1f))
                StatCard("Distance", "%.1f km".format(lifetime.distanceM / 1000), Modifier.weight(1f))
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("Top speed", "${lifetime.maxKmh.toInt()} km/h", Modifier.weight(1f))
                StatCard("Violations", "${lifetime.violations}", Modifier.weight(1f), MporaColors.Violation)
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("Time within limit", if (lifetime.driveSec == 0L) "--" else "$safePct%", Modifier.weight(1f), MporaColors.Safe)
                StatCard("Drive time", formatDuration(lifetime.driveSec), Modifier.weight(1f))
            }
        }
        item { Spacer(Modifier.height(6.dp)); Text("Recent trips", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MporaColors.Text) }
        if (history.isEmpty()) {
            item { Text("No trips yet. Start a drive (or turn on Mock GPS in Settings).", color = MporaColors.Muted) }
        }
        items(history) { t -> TripRow(t) }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier, accent: Color = MporaColors.Text) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = MporaColors.Surface)) {
        Column(Modifier.padding(14.dp)) {
            Text(label, color = MporaColors.Muted, fontSize = 12.sp)
            Text(value, color = accent, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun TripRow(t: Trip) {
    val fmt = SimpleDateFormat("d MMM, HH:mm", Locale.getDefault())
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MporaColors.Surface)) {
        Column(Modifier.padding(14.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(fmt.format(Date(t.startMs)) + if (t.mock) "  (mock)" else "", color = MporaColors.Text, fontWeight = FontWeight.Bold)
                Text("%.1f km".format(t.distanceM / 1000), color = MporaColors.Text)
            }
            Text(
                "Top ${t.maxKmh.toInt()} km/h, avg ${t.avgKmh.toInt()} km/h, " +
                    "${t.violations} violation${if (t.violations == 1) "" else "s"}, " +
                    formatDuration(t.safeSec + t.warnSec + t.violSec),
                color = MporaColors.Muted, fontSize = 13.sp,
            )
        }
    }
}

private fun formatDuration(sec: Long): String {
    val h = sec / 3600
    val m = (sec % 3600) / 60
    val s = sec % 60
    return if (h > 0) "${h}h ${m}m" else if (m > 0) "${m}m ${s}s" else "${s}s"
}
