package com.vamsi.easyandroidpermissions.kmp

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Swift-friendly entry point for requesting and observing permissions on iOS when consuming
 * `EasyAndroidPermissions.framework` directly from SwiftUI or UIKit.
 */
public class EasyPermissionsIos internal constructor(
    private val manager: IosMultiplatformPermissionManager = IosMultiplatformPermissionManager(),
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** Returns the current status of [permission] without triggering an iOS prompt. */
    public fun getPermissionState(permission: CommonPermission): CommonPermissionResult =
        manager.getPermissionState(permission)

    /** Requests [permission] and suspends (bridged as Swift `async`) until the prompt finishes. */
    public suspend fun request(permission: CommonPermission): CommonPermissionResult =
        manager.request(permission)

    /** Requests [permissions] sequentially and returns each resulting status. */
    public suspend fun requestMultiple(
        permissions: List<CommonPermission>,
    ): Map<CommonPermission, CommonPermissionResult> =
        manager.requestMultiple(permissions)

    /** Opens this app's page in the iOS Settings app. */
    public fun openAppSettings() {
        manager.openAppSettings()
    }

    /**
     * Subscribes to tracked permission state updates on the main queue, including refreshes
     * triggered when the user returns from iOS Settings.
     *
     * @return A cancellation callback that stops observing when invoked.
     */
    public fun observeStates(
        onChange: (Map<CommonPermission, CommonPermissionResult>) -> Unit,
    ): () -> Unit {
        val job = scope.launch {
            manager.permissionStates.collect { states ->
                onChange(states)
            }
        }
        return { job.cancel() }
    }

    /** Stops all active state observers and unregisters the foreground notification listener. */
    public fun dispose() {
        scope.cancel()
        manager.dispose()
    }

    public companion object {
        /** Creates a new [EasyPermissionsIos] instance. */
        public fun create(): EasyPermissionsIos = EasyPermissionsIos()
    }
}
