package com.kubukubukuku.shalatguard

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kubukubukuku.shalatguard.ui.MainViewModel
import com.kubukubukuku.shalatguard.ui.screens.HomeScreen
import com.kubukubukuku.shalatguard.ui.screens.SettingsScreen
import com.kubukubukuku.shalatguard.ui.theme.ShalatGuardTheme
import com.kubukubukuku.shalatguard.util.OemBatteryHelper
import com.kubukubukuku.shalatguard.util.PermissionHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ShalatGuardTheme {
                ShalatGuardApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun ShalatGuardApp(viewModel: MainViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        viewModel.refreshPermissionsAndSchedule()
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            viewModel.refreshGpsLocation()
        } else {
            viewModel.showMessage("Izin lokasi ditolak. Anda bisa mengaktifkannya di Pengaturan.")
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.refreshPermissionsAndSchedule()
        if (!granted) {
            PermissionHelper.openNotificationSettings(context)
        }
    }

    // Auto-refresh permission statuses with a 300ms delay when returning from Android Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                coroutineScope.launch {
                    delay(300L)
                    viewModel.refreshPermissionsAndSchedule()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(uiState.statusMessage) {
        val message = uiState.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearStatusMessage()
    }

    val requestLocationAction = {
        locationPermissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ),
        )
    }

    val requestNotificationAction = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            PermissionHelper.openNotificationSettings(context)
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Rounded.Home, contentDescription = "Beranda") },
                    label = { Text("Beranda") },
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Rounded.Settings, contentDescription = "Pengaturan") },
                    label = { Text("Pengaturan") },
                )
            }
        },
    ) { innerPadding ->
        when (selectedTab) {
            0 -> HomeScreen(
                uiState = uiState,
                onToggleProtection = viewModel::toggleProtection,
                onRefreshLocation = {
                    if (uiState.permissions.locationGranted) {
                        viewModel.refreshGpsLocation()
                    } else {
                        requestLocationAction()
                    }
                },
                onTriggerTestBlock = viewModel::triggerTestBlock,
                onRequestOverlay = { PermissionHelper.openOverlaySettings(context) },
                onRequestExactAlarm = { PermissionHelper.openExactAlarmSettings(context) },
                onRequestLocation = requestLocationAction,
                onRequestNotification = requestNotificationAction,
                onRequestDndPolicy = { PermissionHelper.openDndPolicySettings(context) },
                onRequestBatteryOptimization = {
                    PermissionHelper.requestIgnoreBatteryOptimizations(context)
                },
                modifier = Modifier.padding(innerPadding),
            )

            else -> SettingsScreen(
                uiState = uiState,
                onUpdatePrayerConfig = viewModel::updatePrayerConfig,
                onToggleAutoDnd = viewModel::toggleAutoDnd,
                onUpdatePreBlockReminder = viewModel::updatePreBlockReminder,
                onToggleCallAndAlarmBypass = viewModel::toggleCallAndAlarmBypass,
                onUpdateJumatConfig = viewModel::updateJumatConfig,
                onRefreshLocation = {
                    if (uiState.permissions.locationGranted) {
                        viewModel.refreshGpsLocation()
                    } else {
                        requestLocationAction()
                    }
                },
                onResetDefaultLocation = viewModel::resetDefaultLocation,
                onRequestOverlay = { PermissionHelper.openOverlaySettings(context) },
                onRequestExactAlarm = { PermissionHelper.openExactAlarmSettings(context) },
                onRequestLocation = requestLocationAction,
                onRequestNotification = requestNotificationAction,
                onRequestDndPolicy = { PermissionHelper.openDndPolicySettings(context) },
                onRequestBatteryOptimization = {
                    PermissionHelper.requestIgnoreBatteryOptimizations(context)
                },
                onOpenAutoStartSettings = { OemBatteryHelper.openAutoStartOrAppSettings(context) },
                onCheckUpdates = viewModel::checkForUpdates,
                onDownloadUpdate = viewModel::downloadAndInstallUpdate,
                onInstallDownloadedApk = viewModel::installDownloadedApk,
                modifier = Modifier.padding(innerPadding),
            )
        }
    }
}
