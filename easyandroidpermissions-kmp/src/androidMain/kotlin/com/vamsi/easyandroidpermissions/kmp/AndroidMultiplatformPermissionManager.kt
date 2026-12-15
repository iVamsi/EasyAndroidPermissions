package com.vamsi.easyandroidpermissions.kmp

import android.Manifest
import android.content.Context
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.vamsi.easyandroidpermissions.LocationAccuracy
import com.vamsi.easyandroidpermissions.LocationPermissionResult
import com.vamsi.easyandroidpermissions.MediaAccess
import com.vamsi.easyandroidpermissions.PermissionManager
import com.vamsi.easyandroidpermissions.PermissionResult
import com.vamsi.easyandroidpermissions.createPermissionSettingsIntent
import com.vamsi.easyandroidpermissions.getLocationPermissionState
import com.vamsi.easyandroidpermissions.getMediaAccess
import com.vamsi.easyandroidpermissions.rememberPermissionManager
import com.vamsi.easyandroidpermissions.requestLocation
import com.vamsi.easyandroidpermissions.requestMedia
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Wraps an Android [PermissionManager] as a [MultiplatformPermissionManager] so shared KMP
 * business logic can request and observe [CommonPermission] values on Android.
 */
public fun PermissionManager.asMultiplatform(
    contextProvider: () -> Context,
): MultiplatformPermissionManager = AndroidMultiplatformPermissionManager(
    delegate = this,
    contextProvider = contextProvider,
)

@Composable
public actual fun rememberMultiplatformPermissionManager(): MultiplatformPermissionManager {
    val context = LocalContext.current
    val currentContext by rememberUpdatedState(context)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val delegate = rememberPermissionManager()
    val manager = remember(delegate) {
        AndroidMultiplatformPermissionManager(
            delegate = delegate,
            contextProvider = { currentContext },
        )
    }

    LaunchedEffect(delegate, manager) {
        delegate.permissionStates.collect {
            manager.syncTrackedPermissions()
        }
    }

    DisposableEffect(lifecycle, manager) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                manager.syncTrackedPermissions()
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
        }
    }

    return manager
}

internal class AndroidMultiplatformPermissionManager(
    private val delegate: PermissionManager,
    private val contextProvider: () -> Context,
) : MultiplatformPermissionManager {

    private val requestMutex = Mutex()
    private val trackedPermissions = mutableSetOf<CommonPermission>()
    private val _permissionStates = MutableStateFlow<Map<CommonPermission, CommonPermissionResult>>(emptyMap())

    override val permissionStates: StateFlow<Map<CommonPermission, CommonPermissionResult>> =
        _permissionStates.asStateFlow()

    override suspend fun request(permission: CommonPermission): CommonPermissionResult =
        requestMutex.withLock {
            val result = when (permission) {
                CommonPermission.Camera ->
                    delegate.request(Manifest.permission.CAMERA).toCommonResult()

                CommonPermission.Microphone ->
                    delegate.request(Manifest.permission.RECORD_AUDIO).toCommonResult()

                CommonPermission.LocationPrecise ->
                    delegate.requestLocation(LocationAccuracy.Precise).toCommonPreciseResult()

                CommonPermission.LocationCoarse ->
                    delegate.requestLocation(LocationAccuracy.Coarse).toCommonCoarseResult()

                CommonPermission.Gallery ->
                    delegate.requestMedia(includeVideo = true).toCommonResult()

                CommonPermission.Notifications -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        delegate.request(Manifest.permission.POST_NOTIFICATIONS).toCommonResult()
                    } else {
                        legacyNotificationState()
                    }
                }
            }
            recordState(permission, result)
            result
        }

    override suspend fun requestMultiple(
        permissions: List<CommonPermission>,
    ): Map<CommonPermission, CommonPermissionResult> {
        if (permissions.isEmpty()) return emptyMap()
        val distinct = permissions.distinct()
        val results = LinkedHashMap<CommonPermission, CommonPermissionResult>(distinct.size)
        for (permission in distinct) {
            results[permission] = request(permission)
        }
        return results
    }

    override fun getPermissionState(permission: CommonPermission): CommonPermissionResult {
        val state = computeState(permission)
        recordState(permission, state)
        return state
    }

    override fun openAppSettings() {
        val context = contextProvider()
        context.startActivity(context.createPermissionSettingsIntent())
    }

    internal fun syncTrackedPermissions() {
        val tracked = trackedPermissions.toList()
        if (tracked.isEmpty()) return
        val current = _permissionStates.value
        val updated = current.toMutableMap()
        var changed = false
        for (permission in tracked) {
            val fresh = computeState(permission)
            if (updated[permission] != fresh) {
                updated[permission] = fresh
                changed = true
            }
        }
        if (changed) {
            _permissionStates.value = updated
        }
    }

    private fun computeState(permission: CommonPermission): CommonPermissionResult = when (permission) {
        CommonPermission.Camera ->
            delegate.getPermissionState(Manifest.permission.CAMERA).toCommonResult()

        CommonPermission.Microphone ->
            delegate.getPermissionState(Manifest.permission.RECORD_AUDIO).toCommonResult()

        CommonPermission.LocationPrecise ->
            delegate.getLocationPermissionState(LocationAccuracy.Precise).toCommonPreciseResult()

        CommonPermission.LocationCoarse ->
            delegate.getLocationPermissionState(LocationAccuracy.Coarse).toCommonCoarseResult()

        CommonPermission.Gallery ->
            delegate.getMediaAccess(includeVideo = true).toCommonResult()

        CommonPermission.Notifications -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                delegate.getPermissionState(Manifest.permission.POST_NOTIFICATIONS).toCommonResult()
            } else {
                legacyNotificationState()
            }
        }
    }

    private fun legacyNotificationState(): CommonPermissionResult =
        if (NotificationManagerCompat.from(contextProvider()).areNotificationsEnabled()) {
            CommonPermissionResult.Granted
        } else {
            CommonPermissionResult.Denied(canRequestAgain = false, shouldShowRationale = false)
        }

    private fun recordState(permission: CommonPermission, result: CommonPermissionResult) {
        trackedPermissions.add(permission)
        val current = _permissionStates.value
        if (current[permission] != result) {
            _permissionStates.value = current + (permission to result)
        }
    }
}

private fun PermissionResult.toCommonResult(): CommonPermissionResult = when (this) {
    PermissionResult.Granted -> CommonPermissionResult.Granted
    is PermissionResult.Denied -> CommonPermissionResult.Denied(
        canRequestAgain = canRequestAgain,
        shouldShowRationale = shouldShowRationale,
    )
}

private fun MediaAccess.toCommonResult(): CommonPermissionResult = when (this) {
    MediaAccess.Full -> CommonPermissionResult.Granted
    MediaAccess.Partial -> CommonPermissionResult.Partial
    is MediaAccess.Denied -> CommonPermissionResult.Denied(
        canRequestAgain = canRequestAgain,
        shouldShowRationale = shouldShowRationale,
    )
}

private fun LocationPermissionResult.toCommonPreciseResult(): CommonPermissionResult = when (this) {
    LocationPermissionResult.Precise -> CommonPermissionResult.Granted
    LocationPermissionResult.Approximate -> CommonPermissionResult.Partial
    is LocationPermissionResult.Denied -> CommonPermissionResult.Denied(
        canRequestAgain = canRequestAgain,
        shouldShowRationale = shouldShowRationale,
    )
}

private fun LocationPermissionResult.toCommonCoarseResult(): CommonPermissionResult = when (this) {
    LocationPermissionResult.Precise,
    LocationPermissionResult.Approximate,
    -> CommonPermissionResult.Granted

    is LocationPermissionResult.Denied -> CommonPermissionResult.Denied(
        canRequestAgain = canRequestAgain,
        shouldShowRationale = shouldShowRationale,
    )
}
