package com.vamsi.easyandroidpermissions.kmp

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.launch

/**
 * Creates and remembers a platform-backed [MultiplatformPermissionManager] inside a
 * Compose Multiplatform composition.
 */
@Composable
public expect fun rememberMultiplatformPermissionManager(): MultiplatformPermissionManager

/**
 * Reactive state holder for a single [CommonPermission] in Compose Multiplatform.
 *
 * Reading [status], [isGranted], or [isGrantedOrPartial] during composition recomposes
 * automatically when the permission changes, including when the user returns from system Settings.
 */
@Stable
public interface CommonPermissionState {
    /** The permission being tracked. */
    public val permission: CommonPermission

    /** Current [CommonPermissionResult] for [permission]. */
    public val status: CommonPermissionResult

    /** True when [status] is [CommonPermissionResult.Granted]. */
    public val isGranted: Boolean
        get() = status.isGranted

    /** True when [status] is [CommonPermissionResult.Granted] or [CommonPermissionResult.Partial]. */
    public val isGrantedOrPartial: Boolean
        get() = status.isGrantedOrPartial

    /** Launches the platform permission prompt for [permission]. */
    public fun launchPermissionRequest()

    /** Opens the app's system Settings screen. */
    public fun openAppSettings()
}

/**
 * Creates and remembers a reactive [CommonPermissionState] for [permission].
 *
 * @param permission The cross-platform permission to observe and request.
 * @param manager Optional shared [MultiplatformPermissionManager]; defaults to
 *   [rememberMultiplatformPermissionManager].
 * @param onPermissionResult Optional callback invoked after [CommonPermissionState.launchPermissionRequest]
 *   completes.
 */
@Composable
public fun rememberCommonPermissionState(
    permission: CommonPermission,
    manager: MultiplatformPermissionManager = rememberMultiplatformPermissionManager(),
    onPermissionResult: (CommonPermissionResult) -> Unit = {},
): CommonPermissionState {
    val scope = rememberCoroutineScope()
    val currentOnResult by rememberUpdatedState(onPermissionResult)
    val initialStatus = remember(manager, permission) {
        manager.getPermissionState(permission)
    }
    val trackedStates = manager.permissionStates.collectAsState()

    return remember(manager, permission, scope) {
        object : CommonPermissionState {
            override val permission: CommonPermission = permission

            override val status: CommonPermissionResult
                get() = trackedStates.value[permission] ?: initialStatus

            override fun launchPermissionRequest() {
                scope.launch {
                    val result = manager.request(permission)
                    currentOnResult(result)
                }
            }

            override fun openAppSettings() {
                manager.openAppSettings()
            }
        }
    }
}

/**
 * Declarative Compose Multiplatform wrapper that renders UI based on the current state of
 * [permission].
 *
 * - Renders [onGranted] when [CommonPermissionResult.Granted] (and when [CommonPermissionResult.Partial]
 *   if [onPartial] is `null`).
 * - Renders [onPartial] when [CommonPermissionResult.Partial] and [onPartial] is provided.
 * - Renders [onRationale] when denied and the platform dialog can still be shown (`canRequestAgain == true`).
 * - Renders [onDenied] when permanently denied (`canRequestAgain == false`).
 */
@Composable
public fun CommonPermissionRequired(
    permission: CommonPermission,
    manager: MultiplatformPermissionManager = rememberMultiplatformPermissionManager(),
    onGranted: @Composable () -> Unit,
    onPartial: (@Composable (onRequestAgain: () -> Unit) -> Unit)? = null,
    onRationale: @Composable (shouldShowRationale: Boolean, onRequest: () -> Unit) -> Unit,
    onDenied: @Composable (canRequestAgain: Boolean, onOpenSettings: () -> Unit) -> Unit,
) {
    val state = rememberCommonPermissionState(permission = permission, manager = manager)

    when (val currentStatus = state.status) {
        CommonPermissionResult.Granted -> onGranted()
        CommonPermissionResult.Partial -> {
            if (onPartial != null) {
                onPartial { state.launchPermissionRequest() }
            } else {
                onGranted()
            }
        }

        is CommonPermissionResult.Denied -> {
            if (currentStatus.canRequestAgain) {
                onRationale(currentStatus.shouldShowRationale) {
                    state.launchPermissionRequest()
                }
            } else {
                onDenied(currentStatus.canRequestAgain) {
                    state.openAppSettings()
                }
            }
        }
    }
}
