package com.vamsi.easyandroidpermissions.samples.cmp

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.vamsi.easyandroidpermissions.kmp.CommonPermission
import com.vamsi.easyandroidpermissions.kmp.CommonPermissionRequired
import com.vamsi.easyandroidpermissions.kmp.CommonPermissionResult
import com.vamsi.easyandroidpermissions.kmp.isGrantedOrPartial
import com.vamsi.easyandroidpermissions.kmp.rememberCommonPermissionState
import com.vamsi.easyandroidpermissions.kmp.rememberMultiplatformPermissionManager
import com.vamsi.snapnotify.SnapNotify
import com.vamsi.snapnotify.SnapNotifyProvider
import kotlinx.coroutines.launch

/**
 * Shared Compose Multiplatform demo screen running identical Kotlin code on Android and iOS.
 */
@Composable
fun PermissionsCmpApp(platformName: String) {
    MaterialTheme {
        SnapNotifyProvider {
            PermissionsCmpScreen(platformName = platformName)
        }
    }
}

@Composable
private fun PermissionsCmpScreen(platformName: String) {
    val manager = rememberMultiplatformPermissionManager()
    val scope = rememberCoroutineScope()
    var isRequestingAll by remember { mutableStateOf(false) }

    val demoPermissions = remember {
        listOf(
            CommonPermission.Camera to "Camera",
            CommonPermission.Microphone to "Microphone",
            CommonPermission.LocationPrecise to "Location (Precise)",
            CommonPermission.LocationCoarse to "Location (Approximate)",
            CommonPermission.Gallery to "Photos & Videos",
            CommonPermission.Notifications to "Notifications",
        )
    }

    Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "EasyAndroidPermissions CMP ($platformName)",
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(
                text = "100% shared Compose Multiplatform UI powered by :easyandroidpermissions-kmp and SnapNotify.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            ElevatedButton(
                onClick = {
                    scope.launch {
                        isRequestingAll = true
                        val results = manager.requestMultiple(demoPermissions.map { it.first })
                        val allowedCount = results.values.count { it.isGrantedOrPartial }
                        when {
                            allowedCount == results.size ->
                                SnapNotify.showSuccess("All $allowedCount permissions granted on $platformName")

                            allowedCount > 0 ->
                                SnapNotify.showWarning("$allowedCount of ${results.size} permissions granted")

                            else ->
                                SnapNotify.showError("Permissions denied. Open Settings to grant manually.")
                        }
                        isRequestingAll = false
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !isRequestingAll,
            ) {
                if (isRequestingAll) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text("Request All Permissions")
            }

            HorizontalDivider()

            Text(
                text = "Declarative CommonPermissionRequired (Gallery)",
                style = MaterialTheme.typography.titleMedium,
            )

            CommonPermissionRequired(
                permission = CommonPermission.Gallery,
                manager = manager,
                onGranted = {
                    Text(
                        text = "✓ Full photo library access granted",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                },
                onPartial = { onRequestAgain ->
                    OutlinedButton(
                        onClick = onRequestAgain,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Partial Gallery Access — Request More")
                    }
                },
                onRationale = { shouldShowRationale, onRequest ->
                    OutlinedButton(
                        onClick = onRequest,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(if (shouldShowRationale) "Gallery needed — Tap to Allow" else "Request Gallery Access")
                    }
                },
                onDenied = { _, onOpenSettings ->
                    OutlinedButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Open Settings for Gallery")
                    }
                },
            )

            HorizontalDivider()

            Text(
                text = "Individual Permissions",
                style = MaterialTheme.typography.titleMedium,
            )

            demoPermissions.forEach { (permission, label) ->
                val permissionState = rememberCommonPermissionState(
                    permission = permission,
                    manager = manager,
                ) { result ->
                    when (result) {
                        CommonPermissionResult.Granted ->
                            SnapNotify.showSuccess("$label granted")

                        CommonPermissionResult.Partial ->
                            SnapNotify.showInfo("$label granted with partial access")

                        is CommonPermissionResult.Denied -> if (result.canRequestAgain) {
                            SnapNotify.showError("$label denied")
                        } else {
                            SnapNotify.showWarning(
                                message = "$label denied permanently",
                                actionLabel = "Settings",
                                onAction = { manager.openAppSettings() },
                            )
                        }
                    }
                }
                CmpPermissionCard(
                    label = label,
                    status = permissionState.status,
                    onRequest = { permissionState.launchPermissionRequest() },
                    onOpenSettings = { permissionState.openAppSettings() },
                )
            }

            OutlinedButton(
                onClick = { manager.openAppSettings() },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Open App Settings")
            }
        }
    }
}

@Composable
private fun CmpPermissionCard(
    label: String,
    status: CommonPermissionResult,
    onRequest: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val statusText = when (status) {
        CommonPermissionResult.Granted -> "Granted"
        CommonPermissionResult.Partial -> "Partial access"
        is CommonPermissionResult.Denied ->
            if (status.canRequestAgain) "Not granted" else "Denied (Settings needed)"
    }
    val statusColor = when (status) {
        CommonPermissionResult.Granted -> MaterialTheme.colorScheme.primary
        CommonPermissionResult.Partial -> MaterialTheme.colorScheme.tertiary
        is CommonPermissionResult.Denied -> MaterialTheme.colorScheme.error
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = label, style = MaterialTheme.typography.titleSmall)
                Text(text = statusText, style = MaterialTheme.typography.bodySmall, color = statusColor)
            }

            when (status) {
                CommonPermissionResult.Granted -> Text(
                    text = "✓",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                )

                CommonPermissionResult.Partial -> OutlinedButton(onClick = onOpenSettings) {
                    Text("Settings")
                }

                is CommonPermissionResult.Denied -> {
                    if (status.canRequestAgain) {
                        Button(onClick = onRequest) { Text("Request") }
                    } else {
                        OutlinedButton(onClick = onOpenSettings) { Text("Settings") }
                    }
                }
            }
        }
    }
}
