package com.vamsi.easyandroidpermissions.kmp

import kotlinx.coroutines.flow.StateFlow

/**
 * Cross-platform coroutine-based permission manager for Android and iOS.
 */
public interface MultiplatformPermissionManager {

    /**
     * Observable [StateFlow] of the latest known states for permissions queried or requested
     * through this manager. Updates automatically when the app returns to the foreground.
     */
    public val permissionStates: StateFlow<Map<CommonPermission, CommonPermissionResult>>

    /**
     * Requests [permission] and suspends until the platform dialog finishes.
     */
    public suspend fun request(permission: CommonPermission): CommonPermissionResult

    /**
     * Requests each permission in [permissions] and returns a map of the resulting states.
     */
    public suspend fun requestMultiple(
        permissions: List<CommonPermission>,
    ): Map<CommonPermission, CommonPermissionResult>

    /**
     * Returns the current status of [permission] without triggering a platform dialog.
     */
    public fun getPermissionState(permission: CommonPermission): CommonPermissionResult

    /**
     * Returns the current status for each permission in [permissions] without triggering dialogs.
     */
    public fun getPermissionStates(
        permissions: List<CommonPermission>,
    ): Map<CommonPermission, CommonPermissionResult> =
        permissions.associateWith { getPermissionState(it) }

    /**
     * Opens the operating system Settings screen for this app so the user can manually grant
     * denied permissions.
     */
    public fun openAppSettings()
}
