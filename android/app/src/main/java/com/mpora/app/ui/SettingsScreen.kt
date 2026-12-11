package com.mpora.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mpora.app.BuildConfig
import com.mpora.app.data.AppSettings
import com.mpora.app.data.StatusLogic

@Composable
fun SettingsScreen(
    settings: AppSettings,
    cloudConfigured: Boolean,
    dbStatus: String,
    onMockGps: (Boolean) -> Unit,
    onAudio: (Boolean) -> Unit,
    onFallbackLimit: (Int) -> Unit,
    onClearStats: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Settings", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MporaColors.Text)

        SwitchRow(
            title = "Mock GPS mode",
            subtitle = "Simulates a drive along real roads in Mbarara (safe, warning and violation zones, with a weak-GPS patch). Use it to test without moving.",
            checked = settings.mockGps, onChange = onMockGps,
        )
        HorizontalDivider(color = MporaColors.Border)
        SwitchRow(
            title = "Audio alert",
            subtitle = "Play a tone when you enter a violation.",
            checked = settings.audioAlert, onChange = onAudio,
        )
        HorizontalDivider(color = MporaColors.Border)

        Column {
            Text("Fallback speed limit: ${settings.fallbackLimitKmh} km/h", color = MporaColors.Text, fontWeight = FontWeight.Medium)
            Text(
                "Layer 3: used on real GPS when no zone or mapped road is close to you. Choose a conservative value.",
                color = MporaColors.Muted, fontSize = 13.sp,
            )
            Slider(
                value = settings.fallbackLimitKmh / 10f,
                onValueChange = { onFallbackLimit(it.toInt() * 10) },
                valueRange = 3f..12f, steps = 8,
            )
        }
        HorizontalDivider(color = MporaColors.Border)

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("How the colours work", color = MporaColors.Text, fontWeight = FontWeight.Medium)
            Text("Green: more than ${StatusLogic.APPROACH_MARGIN} km/h under the limit", color = MporaColors.Safe, fontSize = 13.sp)
            Text("Orange: within ${StatusLogic.APPROACH_MARGIN} km/h of the limit, up to ${StatusLogic.VIOLATION_MARGIN} km/h over", color = MporaColors.Warning, fontSize = 13.sp)
            Text("Red: more than ${StatusLogic.VIOLATION_MARGIN} km/h over (plus audio alert)", color = MporaColors.Violation, fontSize = 13.sp)
        }
        HorizontalDivider(color = MporaColors.Border)

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Data", color = MporaColors.Text, fontWeight = FontWeight.Medium)
            Text(dbStatus, color = MporaColors.Muted, fontSize = 13.sp)
            Text(
                if (cloudConfigured) "Cloud sync: Firebase connected" else "Cloud sync: off (add google-services.json)",
                color = MporaColors.Muted, fontSize = 13.sp,
            )
            Text(
                if (BuildConfig.MAPBOX_PUBLIC_TOKEN.isBlank()) "Map: no Mapbox token set" else "Map: Mapbox token set",
                color = MporaColors.Muted, fontSize = 13.sp,
            )
            OutlinedButton(onClick = onClearStats) { Text("Clear my statistics") }
        }
        Text("Mpora ${BuildConfig.VERSION_NAME}", color = MporaColors.Muted, fontSize = 12.sp)
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = MporaColors.Text, fontWeight = FontWeight.Medium)
            Text(subtitle, color = MporaColors.Muted, fontSize = 13.sp)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
