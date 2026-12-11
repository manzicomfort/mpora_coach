package com.mpora.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mpora.app.data.GpsQuality
import com.mpora.app.data.ReportReason

@Composable
fun DriveScreen(
    state: DriveUiState,
    mockMode: Boolean,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onReport: (Int?, ReportReason, String) -> Unit,
) {
    var showReport by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            GpsAccuracyChip(state.quality, state.fix?.accuracyM)
            if (mockMode) Pill("MOCK GPS", MporaColors.Warning)
        }

        SpeedCircle(
            speedKmh = state.speedKmh,
            limitKmh = state.limitKmh,
            status = state.status,
            violations = state.session.violations,
            active = state.driving && state.fix != null,
            modifier = Modifier.widthIn(max = 340.dp).fillMaxWidth(),
        )

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            RoadNameLabel(state.roadName, state.driving)
            if (state.driving && state.limitReason != null) {
                Text(state.limitReason, color = MporaColors.Muted, fontSize = 12.sp)
            }
            Spacer(Modifier.height(10.dp))
            if (state.driving && state.quality == GpsQuality.POOR) {
                Text("Weak GPS signal: the limit and speed may be wrong.", color = MporaColors.Warning, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
            }
            state.message?.let {
                Text(it, color = MporaColors.Muted, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
            }
            if (state.driving) {
                Button(
                    onClick = onStop,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MporaColors.Violation),
                ) { Text("Stop drive", fontSize = 16.sp) }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { showReport = true },
                    enabled = state.fix != null,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) { Text("Report incorrect limit") }
            } else {
                Button(
                    onClick = onStart,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MporaColors.Safe, contentColor = Color.White),
                ) { Text("Start drive", fontSize = 16.sp) }
            }
        }
    }

    if (showReport) {
        ReportDialog(
            shownLimit = state.limitKmh,
            onDismiss = { showReport = false },
            onSubmit = { limit, reason, note ->
                onReport(limit, reason, note)
                showReport = false
            },
        )
    }
}

@Composable
fun GpsAccuracyChip(quality: GpsQuality, accuracyM: Float?) {
    val (label, color) = when (quality) {
        GpsQuality.GOOD -> "GPS good" to MporaColors.Safe
        GpsQuality.FAIR -> "GPS fair" to MporaColors.Warning
        GpsQuality.POOR -> "GPS weak" to MporaColors.Violation
        GpsQuality.NONE -> "No GPS fix" to MporaColors.Muted
    }
    val suffix = accuracyM?.let { " ±${it.toInt()} m" } ?: ""
    Pill(label + suffix, color)
}

@Composable
fun Pill(text: String, color: Color) {
    Surface(
        shape = CircleShape, color = MporaColors.Surface,
        border = BorderStroke(1.5.dp, color),
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(Modifier.size(9.dp), shape = CircleShape, color = color) {}
            Spacer(Modifier.size(8.dp))
            Text(text, color = MporaColors.Text, fontSize = 12.sp)
        }
    }
}

@Composable
private fun ReportDialog(
    shownLimit: Int,
    onDismiss: () -> Unit,
    onSubmit: (Int?, ReportReason, String) -> Unit,
) {
    var limitText by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf(ReportReason.WRONG_LIMIT) }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Report incorrect limit") },
        text = {
            Column {
                Text("Mpora is showing $shownLimit km/h here. Your report is saved with this location.", fontSize = 13.sp, color = MporaColors.Muted)
                Spacer(Modifier.height(12.dp))
                ReportReason.entries.forEach { r ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = reason == r, onClick = { reason = r })
                        Text(r.label)
                    }
                }
                OutlinedTextField(
                    value = limitText,
                    onValueChange = { limitText = it.filter(Char::isDigit).take(3) },
                    label = { Text("Correct limit (km/h), if known") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = note, onValueChange = { note = it.take(300) },
                    label = { Text("Note (optional)") }, modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSubmit(limitText.toIntOrNull(), reason, note.trim()) }) { Text("Send report") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Name of the road the vehicle is on. */
@Composable
fun RoadNameLabel(name: String?, driving: Boolean, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Default.Place, contentDescription = null, tint = MporaColors.Brand, modifier = Modifier.size(20.dp))
        Spacer(Modifier.size(6.dp))
        Text(
            text = when {
                !driving -> "Start a drive to see the road name"
                name.isNullOrBlank() -> "Finding road name..."
                else -> name
            },
            color = if (name.isNullOrBlank()) MporaColors.Muted else MporaColors.Text,
            fontSize = 17.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}
