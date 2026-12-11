package com.mpora.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.mpora.app.data.SpeedStatus

object MporaColors {
    val Bg = Color(0xFFFFFFFF)
    val Surface = Color(0xFFF1F5F9)
    val Border = Color(0xFFCBD5E1)
    val Muted = Color(0xFF64748B)
    val Text = Color(0xFF0F172A)
    val Brand = Color(0xFF007F2E)
    val Safe = Color(0xFF16A34A)
    val Warning = Color(0xFFF57C00)
    val Violation = Color(0xFFDC2626)
}

fun SpeedStatus.color(): Color = when (this) {
    SpeedStatus.SAFE -> MporaColors.Safe
    SpeedStatus.WARNING -> MporaColors.Warning
    SpeedStatus.VIOLATION -> MporaColors.Violation
}

private val scheme = lightColorScheme(
    primary = MporaColors.Brand,
    background = MporaColors.Bg,
    surface = MporaColors.Surface,
    onBackground = MporaColors.Text,
    onSurface = MporaColors.Text,
)

@Composable
fun MporaTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, content = content)
}
