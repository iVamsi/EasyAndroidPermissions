package com.vamsi.easyandroidpermissions.demo

import android.Manifest
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vamsi.easyandroidpermissions.LocationAccuracy
import com.vamsi.easyandroidpermissions.LocationPermissionResult
import com.vamsi.easyandroidpermissions.MediaAccess
import com.vamsi.easyandroidpermissions.PermissionManager
import com.vamsi.easyandroidpermissions.PermissionRequired
import com.vamsi.easyandroidpermissions.PermissionResult
import com.vamsi.easyandroidpermissions.SpecialPermission
import com.vamsi.easyandroidpermissions.getLocationPermissionState
import com.vamsi.easyandroidpermissions.isGranted
import com.vamsi.easyandroidpermissions.kmp.CommonPermission
import com.vamsi.easyandroidpermissions.kmp.CommonPermissionRequired
import com.vamsi.easyandroidpermissions.kmp.CommonPermissionResult
import com.vamsi.easyandroidpermissions.kmp.rememberCommonPermissionState
import com.vamsi.easyandroidpermissions.kmp.rememberMultiplatformPermissionManager
import com.vamsi.easyandroidpermissions.requestLocalNetwork
import com.vamsi.easyandroidpermissions.requestLocation
import com.vamsi.easyandroidpermissions.requestMedia
import com.vamsi.easyandroidpermissions.requestSpecialPermission
import com.vamsi.snapnotify.SnapNotify
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun DemoNavigationRow() {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = { context.startActivity(Intent(context, TraditionalActivity::class.java)) },
                modifier = Modifier.weight(1f),
            ) {
                Text("Activity Demo", maxLines = 1)
            }

            OutlinedButton(
                onClick = { context.startActivity(Intent(context, FragmentHostActivity::class.java)) },
                modifier = Modifier.weight(1f),
            ) {
                Text("Fragment Demo", maxLines = 1)
            }
        }

        OutlinedButton(
            onClick = { context.startActivity(Intent(context, CmpDemoActivity::class.java)) },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Shared CMP Demo (Android + iOS UI)", maxLines = 1)
        }
    }
}

@Composable
fun RequestAllPermissionsButton(
    isLoading: Boolean,
    onLoadingChanged: (Boolean) -> Unit,
    commonPermissions: List<Pair<String, String>>,
    permissionManager: PermissionManager,
    scope: CoroutineScope,
) {
    ElevatedButton(
        onClick = {
            scope.launch {
                onLoadingChanged(true)
                val permissions = commonPermissions.map { it.first }
                val currentStatus = permissionManager.getPermissionStates(permissions)
                val permissionsToRequest = currentStatus
                    .filterValues { !it.isGranted }
                    .keys
                    .toList()

                if (permissionsToRequest.isNotEmpty()) {
                    val results = permissionManager.requestMultiple(permissionsToRequest)
                    val grantedCount = results.values.count { it.isGranted }
                    val deniedCount = results.values.count { !it.isGranted }
                    val totalRequested = results.size

                    when {
                        grantedCount == totalRequested ->
                            SnapNotify.showSuccess("✅ All $totalRequested permissions granted!")

                        grantedCount > 0 ->
                            SnapNotify.showWarning(
                                "⚠️ $grantedCount of $totalRequested permissions granted. Check individual permissions for details."
                            )

                        else ->
                            SnapNotify.showError(
                                "❌ All $totalRequested permission requests denied. Tap individual permissions for details."
                            )
                    }

                    if (deniedCount > 0) {
                        delay(1000)
                        SnapNotify.showInfo(
                            "📝 Tip: If a permission was denied twice, you may need to enable it in Settings"
                        )
                    }
                } else {
                    SnapNotify.showSuccess("✅ All permissions are already granted!")
                }

                onLoadingChanged(false)
            }
        },
        modifier = Modifier.fillMaxWidth(),
        enabled = !isLoading,
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text("Request All Permissions")
    }
}

@Composable
fun MultiplatformPermissionsSection() {
    val kmpManager = rememberMultiplatformPermissionManager()
    val notificationsState = rememberCommonPermissionState(
        permission = CommonPermission.Notifications,
        manager = kmpManager,
    ) { result ->
        when (result) {
            CommonPermissionResult.Granted ->
                SnapNotify.showSuccess("✅ Notifications granted via KMP API")

            CommonPermissionResult.Partial ->
                SnapNotify.showInfo("ℹ️ Notifications partially granted via KMP API")

            is CommonPermissionResult.Denied -> if (result.canRequestAgain) {
                SnapNotify.showError("❌ Notifications denied via KMP API")
            } else {
                SnapNotify.showWarning("⚠️ Notifications permanently denied. Open Settings.")
            }
        }
    }

    Text(
        text = "Multiplatform KMP API (v3.0.0)",
        style = MaterialTheme.typography.titleMedium,
    )
    Text(
        text = "Shared Compose Multiplatform API (CommonPermission, rememberCommonPermissionState, " +
            "and CommonPermissionRequired) bridging Android and iOS.",
        style = MaterialTheme.typography.bodySmall,
    )

    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Notifications (CommonPermission)",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = formatCommonResult(notificationsState.status),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (notificationsState.isGranted) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                    )
                }

                when (val status = notificationsState.status) {
                    CommonPermissionResult.Granted,
                    CommonPermissionResult.Partial,
                    -> Text(
                        text = "✓",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )

                    is CommonPermissionResult.Denied -> {
                        if (status.canRequestAgain) {
                            Button(onClick = { notificationsState.launchPermissionRequest() }) {
                                Text("Request")
                            }
                        } else {
                            OutlinedButton(onClick = { notificationsState.openAppSettings() }) {
                                Text("Settings")
                            }
                        }
                    }
                }
            }

            CommonPermissionRequired(
                permission = CommonPermission.Gallery,
                manager = kmpManager,
                onGranted = {
                    Text(
                        text = "✓ KMP Gallery: Full access granted",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                },
                onPartial = { onRequestAgain ->
                    OutlinedButton(
                        onClick = onRequestAgain,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("KMP Gallery: Partial Access (Pick More)")
                    }
                },
                onRationale = { shouldShowRationale, onRequest ->
                    OutlinedButton(
                        onClick = onRequest,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            if (shouldShowRationale) {
                                "Gallery needed — Tap to Allow (KMP)"
                            } else {
                                "Request Gallery via KMP"
                            }
                        )
                    }
                },
                onDenied = { _, onOpenSettings ->
                    OutlinedButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Open Settings for KMP Gallery")
                    }
                },
            )
        }
    }
}

@Composable
fun PhotosAndVideosSection(
    mediaAccess: MediaAccess?,
    permissionManager: PermissionManager,
    scope: CoroutineScope,
    onShowSettingsDialog: (String) -> Unit,
) {
    Text(
        text = "Photos & Videos",
        style = MaterialTheme.typography.titleMedium,
    )
    Text(
        text = "On Android 14+, choose \"Select photos and videos\" to see partial access. " +
            "Change it in Settings and come back: the status updates on resume.",
        style = MaterialTheme.typography.bodySmall,
    )
    Text(
        text = "Status: " + when (mediaAccess) {
            MediaAccess.Full -> "Full access"
            MediaAccess.Partial -> "Partial access (picked items only)"
            is MediaAccess.Denied -> if (mediaAccess.canRequestAgain) "Denied" else "Denied permanently"
            null -> "Unknown"
        },
        style = MaterialTheme.typography.bodyMedium,
    )
    Button(
        onClick = {
            scope.launch {
                when (val access = permissionManager.requestMedia()) {
                    MediaAccess.Full -> SnapNotify.showSuccess("✅ Full photo and video access")
                    MediaAccess.Partial -> SnapNotify.showInfo("ℹ️ Partial access. Tap again to pick more items.")
                    is MediaAccess.Denied -> if (access.canRequestAgain) {
                        SnapNotify.showError("❌ Photo and video access denied")
                    } else {
                        onShowSettingsDialog("Photos & Videos")
                    }
                }
            }
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(if (mediaAccess == MediaAccess.Partial) "Pick More Photos & Videos" else "Request Photos & Videos")
    }
}

@Composable
fun DeclarativeCameraSection() {
    Text(
        text = "Declarative PermissionRequired (Camera)",
        style = MaterialTheme.typography.titleMedium,
    )
    PermissionRequired(
        permission = Manifest.permission.CAMERA,
        onGranted = {
            Text(
                text = "✓ Camera is ready (rendered via PermissionRequired onGranted)",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        },
        onRationale = { shouldShowRationale, onRequest ->
            OutlinedButton(
                onClick = onRequest,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (shouldShowRationale) "Camera needed — Tap to Allow" else "Grant Camera (Declarative)")
            }
        },
        onDenied = { _, onOpenSettings ->
            OutlinedButton(
                onClick = onOpenSettings,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Open Settings to Enable Camera")
            }
        },
    )
}

@Composable
fun GranularLocationSection(
    locationResult: LocationPermissionResult?,
    onLocationResultChanged: (LocationPermissionResult) -> Unit,
    permissionManager: PermissionManager,
    scope: CoroutineScope,
    onShowSettingsDialog: (String) -> Unit,
) {
    Text(
        text = "Granular Location (Precise vs Approximate)",
        style = MaterialTheme.typography.titleMedium,
    )
    Text(
        text = "Request precise or approximate location. Choosing \"Approximate\" returns " +
            "LocationPermissionResult.Approximate; request Precise again to prompt an upgrade.",
        style = MaterialTheme.typography.bodySmall,
    )
    Text(
        text = "Status: " + when (locationResult) {
            LocationPermissionResult.Precise -> "Precise location"
            LocationPermissionResult.Approximate -> "Approximate location"
            is LocationPermissionResult.Denied -> if (locationResult.canRequestAgain) "Denied" else "Denied permanently"
            null -> "Unknown"
        },
        style = MaterialTheme.typography.bodyMedium,
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Button(
            onClick = {
                scope.launch {
                    val result = permissionManager.requestLocation(LocationAccuracy.Precise)
                    onLocationResultChanged(result)
                    when (result) {
                        LocationPermissionResult.Precise ->
                            SnapNotify.showSuccess("✅ Precise location granted")

                        LocationPermissionResult.Approximate ->
                            SnapNotify.showInfo("ℹ️ Approximate location granted. Tap Precise again to upgrade.")

                        is LocationPermissionResult.Denied -> if (result.canRequestAgain) {
                            SnapNotify.showError("❌ Location access denied")
                        } else {
                            onShowSettingsDialog("Location")
                        }
                    }
                }
            },
            modifier = Modifier.weight(1f),
        ) {
            Text(
                if (locationResult == LocationPermissionResult.Approximate) "Upgrade Precise" else "Precise",
                maxLines = 1,
            )
        }
        OutlinedButton(
            onClick = {
                scope.launch {
                    val result = permissionManager.requestLocation(LocationAccuracy.Coarse)
                    onLocationResultChanged(permissionManager.getLocationPermissionState())
                    when (result) {
                        LocationPermissionResult.Precise,
                        LocationPermissionResult.Approximate,
                        -> SnapNotify.showSuccess("✅ Approximate location granted")

                        is LocationPermissionResult.Denied -> if (result.canRequestAgain) {
                            SnapNotify.showError("❌ Approximate location denied")
                        } else {
                            onShowSettingsDialog("Location")
                        }
                    }
                }
            },
            modifier = Modifier.weight(1f),
        ) {
            Text("Approximate", maxLines = 1)
        }
    }
}

@Composable
fun LocalNetworkSection(
    localNetworkResult: PermissionResult?,
    onLocalNetworkResultChanged: (PermissionResult) -> Unit,
    permissionManager: PermissionManager,
    scope: CoroutineScope,
    onShowSettingsDialog: (String) -> Unit,
) {
    Text(
        text = "Local Network (Android 17+)",
        style = MaterialTheme.typography.titleMedium,
    )
    Text(
        text = "Status: " + when (localNetworkResult) {
            PermissionResult.Granted -> "Granted (automatic on Android 16 and earlier)"
            is PermissionResult.Denied -> if (localNetworkResult.canRequestAgain) "Denied" else "Denied permanently"
            null -> "Unknown"
        },
        style = MaterialTheme.typography.bodyMedium,
    )
    OutlinedButton(
        onClick = {
            scope.launch {
                val result = permissionManager.requestLocalNetwork()
                onLocalNetworkResultChanged(result)
                when (result) {
                    PermissionResult.Granted ->
                        SnapNotify.showSuccess("✅ Local network access granted")

                    is PermissionResult.Denied -> if (result.canRequestAgain) {
                        SnapNotify.showError("❌ Local network access denied")
                    } else {
                        onShowSettingsDialog("Local Network")
                    }
                }
            }
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text("Request Local Network Access")
    }
}

@Composable
fun SpecialPermissionsSection(
    canDrawOverlays: Boolean,
    onCanDrawOverlaysChanged: (Boolean) -> Unit,
    permissionManager: PermissionManager,
    scope: CoroutineScope,
) {
    Text(
        text = "Special Permissions (Display Over Other Apps)",
        style = MaterialTheme.typography.titleMedium,
    )
    Text(
        text = "Status: " + if (canDrawOverlays) "Granted" else "Not granted",
        style = MaterialTheme.typography.bodyMedium,
    )
    OutlinedButton(
        onClick = {
            scope.launch {
                val granted = permissionManager.requestSpecialPermission(SpecialPermission.SystemAlertWindow)
                onCanDrawOverlaysChanged(granted)
                if (granted) {
                    SnapNotify.showSuccess("✅ Overlay permission granted")
                } else {
                    SnapNotify.showInfo("ℹ️ Overlay permission not granted")
                }
            }
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(if (canDrawOverlays) "Overlay Permission Granted ✓" else "Request Overlay Permission")
    }
}

@Composable
fun PermissionSettingsDialog(
    permissionName: String,
    onDismiss: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Permission Required",
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Column {
                Text(
                    text = "$permissionName permission has been permanently denied.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "To enable it:",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
                Text(text = "1. Tap 'Open Settings'", style = MaterialTheme.typography.bodySmall)
                Text(text = "2. Find 'Permissions'", style = MaterialTheme.typography.bodySmall)
                Text(text = "3. Enable $permissionName", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(onClick = onOpenSettings) {
                Text("Open Settings")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@Composable
fun PermissionItem(
    displayName: String,
    state: PermissionResult?,
    onRequest: () -> Unit,
) {
    val granted = state?.isGranted == true
    val statusText = when (state) {
        null -> "Not evaluated"
        PermissionResult.Granted -> "Granted"
        is PermissionResult.Denied -> if (state.canRequestAgain) "Denied" else "Denied (Settings needed)"
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (granted) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                )
            }

            if (!granted) {
                Button(onClick = onRequest) {
                    Text("Request")
                }
            } else {
                Text(
                    text = "✓",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

private fun formatCommonResult(result: CommonPermissionResult): String = when (result) {
    CommonPermissionResult.Granted -> "Granted"
    CommonPermissionResult.Partial -> "Partial access"
    is CommonPermissionResult.Denied ->
        if (result.canRequestAgain) "Denied" else "Denied (Settings needed)"
}
