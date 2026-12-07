package com.vamsi.easyandroidpermissions

import android.os.Build

/**
 * Requests access to devices on the local network (`android.permission.ACCESS_LOCAL_NETWORK`).
 *
 * On Android 17 (API 37) and later, this requests the `ACCESS_LOCAL_NETWORK` runtime permission.
 * On Android 16 (API 36) and earlier, `ACCESS_LOCAL_NETWORK` is not a runtime permission on the
 * platform (local network traffic is covered by `INTERNET`), so this returns
 * [PermissionResult.Granted] immediately without showing a dialog.
 *
 * Declare `<uses-permission android:name="android.permission.ACCESS_LOCAL_NETWORK" />` in your
 * manifest when targeting Android 17+.
 */
@androidx.annotation.MainThread
@androidx.annotation.CheckResult
public suspend fun PermissionManager.requestLocalNetwork(): PermissionResult {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.CINNAMON_BUN) {
        return PermissionResult.Granted
    }
    return request(PermissionPresets.localNetwork())
}

/**
 * Returns the current local network permission state without showing a dialog.
 *
 * Returns [PermissionResult.Granted] on Android 16 (API 36) and earlier, where
 * `ACCESS_LOCAL_NETWORK` is not a runtime permission.
 */
public fun PermissionManager.getLocalNetworkState(): PermissionResult {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.CINNAMON_BUN) {
        return PermissionResult.Granted
    }
    return getPermissionState(PermissionPresets.localNetwork())
}
