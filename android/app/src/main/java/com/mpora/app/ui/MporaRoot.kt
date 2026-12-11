package com.mpora.app.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.mpora.app.R
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

private enum class Tab(val label: String) { DRIVE("Drive"), MAP("Map"), STATS("Stats"), SETTINGS("Settings") }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MporaRoot(vm: DriveViewModel = viewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val lifetime by vm.lifetime.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val dbStatus by vm.dbStatus.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(Tab.DRIVE) }

    val context = LocalContext.current
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            granted[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        ) vm.startDrive()
    }
    val startDrive = {
        val hasLocation = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        if (settings.mockGps || hasLocation) vm.startDrive()
        else permission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }

    // Keep the screen on while driving.
    val view = LocalView.current
    DisposableEffect(ui.driving) {
        view.keepScreenOn = ui.driving
        onDispose { view.keepScreenOn = false }
    }

    Scaffold(
        containerColor = MporaColors.Bg,
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(painterResource(R.drawable.mpora_logo), contentDescription = "Mpora logo", modifier = Modifier.size(36.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Mpora", fontWeight = FontWeight.Bold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MporaColors.Bg, titleContentColor = MporaColors.Text),
                actions = {
                    IconButton(onClick = { tab = Tab.SETTINGS }) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings", tint = MporaColors.Text)
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MporaColors.Surface) {
                listOf(
                    Tab.DRIVE to Icons.Default.Home,
                    Tab.MAP to Icons.Default.Place,
                    Tab.STATS to Icons.AutoMirrored.Filled.List,
                ).forEach { (t, icon) ->
                    NavigationBarItem(
                        selected = tab == t, onClick = { tab = t },
                        icon = { Icon(icon, contentDescription = t.label) },
                        label = { Text(t.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color.White, selectedTextColor = MporaColors.Text,
                            indicatorColor = MporaColors.Brand, unselectedIconColor = MporaColors.Muted,
                            unselectedTextColor = MporaColors.Muted,
                        ),
                    )
                }
            }
        },
    ) { padding ->
        val m = Modifier.padding(padding)
        when (tab) {
            Tab.DRIVE -> androidx.compose.foundation.layout.Box(m) {
                DriveScreen(ui, settings.mockGps, onStart = startDrive, onStop = vm::stopDrive, onReport = { l, r, n -> vm.submitReport(l, r, n) })
            }
            Tab.MAP -> androidx.compose.foundation.layout.Box(m) { MapScreen(ui) }
            Tab.STATS -> androidx.compose.foundation.layout.Box(m) { StatsScreen(lifetime, history) }
            Tab.SETTINGS -> androidx.compose.foundation.layout.Box(m) {
                SettingsScreen(
                    settings = settings, cloudConfigured = vm.cloudConfigured, dbStatus = dbStatus,
                    onMockGps = { vm.setMockGps(it) }, onAudio = { vm.setAudioAlert(it) },
                    onFallbackLimit = { vm.setFallbackLimit(it) }, onClearStats = { vm.clearStats() },
                )
            }
        }
    }
}
