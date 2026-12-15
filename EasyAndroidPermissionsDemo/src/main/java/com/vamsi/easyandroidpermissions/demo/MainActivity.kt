package com.vamsi.easyandroidpermissions.demo

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.vamsi.easyandroidpermissions.LocationPermissionResult
import com.vamsi.easyandroidpermissions.MediaAccess
import com.vamsi.easyandroidpermissions.PermissionResult
import com.vamsi.easyandroidpermissions.SpecialPermission
import com.vamsi.easyandroidpermissions.createPermissionSettingsIntent
import com.vamsi.easyandroidpermissions.demo.ui.theme.EasyAndroidPermissionsDemoTheme
import com.vamsi.easyandroidpermissions.getLocalNetworkState
import com.vamsi.easyandroidpermissions.getLocationPermissionState
import com.vamsi.easyandroidpermissions.getMediaAccess
import com.vamsi.easyandroidpermissions.isSpecialPermissionGranted
import com.vamsi.easyandroidpermissions.rememberPermissionManager
import com.vamsi.snapnotify.SnapNotify
import com.vamsi.snapnotify.SnapNotifyProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            EasyAndroidPermissionsDemoTheme {
                SnapNotifyProvider {
                    PermissionDemoScreen()
                }
            }
        }
    }
}

@Composable
fun PermissionDemoScreen(modifier: Modifier = Modifier) {
    val permissionManager = rememberPermissionManager()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var isLoading by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf<String?>(null) }

    val trackedStates by permissionManager.permissionStates.collectAsState()
    var mediaAccess by remember { mutableStateOf<MediaAccess?>(null) }
    var locationResult by remember { mutableStateOf<LocationPermissionResult?>(null) }
    var localNetworkResult by remember { mutableStateOf<PermissionResult?>(null) }
    var canDrawOverlays by remember { mutableStateOf(false) }

    // Tracked states refresh on resume, so this also picks up changes made in Settings.
    LaunchedEffect(trackedStates) {
        mediaAccess = permissionManager.getMediaAccess()
        locationResult = permissionManager.getLocationPermissionState()
        localNetworkResult = permissionManager.getLocalNetworkState()
        canDrawOverlays = permissionManager.isSpecialPermissionGranted(SpecialPermission.SystemAlertWindow)
    }

    val commonPermissions = remember {
        buildList {
            add(Manifest.permission.CAMERA to "Camera")
            add(Manifest.permission.RECORD_AUDIO to "Microphone")
            add(Manifest.permission.ACCESS_FINE_LOCATION to "Location")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(Manifest.permission.BLUETOOTH_CONNECT to "Bluetooth")
            } else {
                add(Manifest.permission.ACCESS_COARSE_LOCATION to "Bluetooth (Legacy)")
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.NEARBY_WIFI_DEVICES to "Nearby Wi-Fi")
            }
        }
    }

    LaunchedEffect(Unit) {
        commonPermissions.forEach { (permission, _) ->
            permissionManager.getPermissionState(permission)
        }
        delay(500)
        SnapNotify.showInfo("👋 Welcome! Try requesting permissions to see EasyAndroidPermissions in action")
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "This demo shows how to use EasyAndroidPermissions to request Android permissions " +
                    "using coroutines in Compose and Compose Multiplatform. Watch for snackbar feedback powered by SnapNotify!",
                style = MaterialTheme.typography.bodyMedium,
            )

            DemoNavigationRow()

            MultiplatformPermissionsSection()

            HorizontalDivider()

            RequestAllPermissionsButton(
                isLoading = isLoading,
                onLoadingChanged = { isLoading = it },
                commonPermissions = commonPermissions,
                permissionManager = permissionManager,
                scope = scope,
            )

            HorizontalDivider()

            Text(
                text = "Individual Permissions",
                style = MaterialTheme.typography.titleMedium,
            )

            commonPermissions.forEach { (permission, displayName) ->
                PermissionItem(
                    displayName = displayName,
                    state = trackedStates[permission],
                    onRequest = {
                        scope.launch {
                            when (val result = permissionManager.request(permission)) {
                                PermissionResult.Granted ->
                                    SnapNotify.showSuccess("✅ $displayName permission granted")

                                is PermissionResult.Denied -> when {
                                    result.shouldShowRationale ->
                                        SnapNotify.showError("❌ $displayName permission denied. Tap to try again.")

                                    !result.canRequestAgain -> {
                                        showSettingsDialog = displayName
                                        SnapNotify.showWarning("⚠️ $displayName permission denied permanently. Open settings.")
                                    }

                                    else ->
                                        SnapNotify.showInfo("ℹ️ $displayName permission denied. Try again or check settings.")
                                }
                            }
                        }
                    },
                )
            }

            HorizontalDivider()

            PhotosAndVideosSection(
                mediaAccess = mediaAccess,
                permissionManager = permissionManager,
                scope = scope,
                onShowSettingsDialog = { showSettingsDialog = it },
            )

            HorizontalDivider()

            DeclarativeCameraSection()

            HorizontalDivider()

            GranularLocationSection(
                locationResult = locationResult,
                onLocationResultChanged = { locationResult = it },
                permissionManager = permissionManager,
                scope = scope,
                onShowSettingsDialog = { showSettingsDialog = it },
            )

            HorizontalDivider()

            LocalNetworkSection(
                localNetworkResult = localNetworkResult,
                onLocalNetworkResultChanged = { localNetworkResult = it },
                permissionManager = permissionManager,
                scope = scope,
                onShowSettingsDialog = { showSettingsDialog = it },
            )

            HorizontalDivider()

            SpecialPermissionsSection(
                canDrawOverlays = canDrawOverlays,
                onCanDrawOverlaysChanged = { canDrawOverlays = it },
                permissionManager = permissionManager,
                scope = scope,
            )
        }
    }

    showSettingsDialog?.let { permissionName ->
        PermissionSettingsDialog(
            permissionName = permissionName,
            onDismiss = { showSettingsDialog = null },
            onOpenSettings = {
                showSettingsDialog = null
                context.startActivity(context.createPermissionSettingsIntent())
            },
        )
    }
}

@Preview(showBackground = true)
@Composable
fun PermissionDemoPreview() {
    EasyAndroidPermissionsDemoTheme {
        PermissionDemoScreen()
    }
}
