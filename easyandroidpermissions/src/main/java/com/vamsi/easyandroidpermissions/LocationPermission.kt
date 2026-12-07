package com.vamsi.easyandroidpermissions

import android.Manifest

/**
 * Desired foreground location accuracy when requesting or querying location permissions.
 */
public enum class LocationAccuracy {
    /** Approximate (city-block level) location via `ACCESS_COARSE_LOCATION`. */
    Coarse,

    /**
     * Precise location via `ACCESS_FINE_LOCATION` and `ACCESS_COARSE_LOCATION`.
     *
     * On Android 12+, Android requires requesting both permissions together so the user can choose
     * either Precise or Approximate access.
     */
    Precise,
}

/**
 * Outcome of a foreground location permission request or status check.
 */
public sealed interface LocationPermissionResult {

    /** Precise location (`ACCESS_FINE_LOCATION`) is granted. */
    public data object Precise : LocationPermissionResult

    /**
     * Approximate location (`ACCESS_COARSE_LOCATION`) is granted, while precise location is not.
     *
     * Call [PermissionManager.requestLocation] with [LocationAccuracy.Precise] again to prompt
     * the user to upgrade from approximate to precise location.
     */
    public data object Approximate : LocationPermissionResult

    /**
     * No location access is granted.
     *
     * @param canRequestAgain True when the system dialog can be shown again.
     * @param shouldShowRationale True if Android recommends showing an in-app rationale before re-requesting.
     */
    public data class Denied(
        val canRequestAgain: Boolean,
        val shouldShowRationale: Boolean,
    ) : LocationPermissionResult
}

/**
 * True when either [LocationPermissionResult.Precise] or [LocationPermissionResult.Approximate]
 * access is granted.
 */
public val LocationPermissionResult.isGranted: Boolean
    get() = this is LocationPermissionResult.Precise || this is LocationPermissionResult.Approximate

/**
 * True when [LocationPermissionResult.Precise] access is granted.
 */
public val LocationPermissionResult.isPrecise: Boolean
    get() = this is LocationPermissionResult.Precise

/**
 * Requests foreground location access at the given [desiredAccuracy].
 *
 * When [desiredAccuracy] is [LocationAccuracy.Precise], both `ACCESS_FINE_LOCATION` and
 * `ACCESS_COARSE_LOCATION` are requested as required on Android 12+. If the user chooses
 * "Approximate" in the system dialog, this returns [LocationPermissionResult.Approximate].
 * Calling this again with [LocationAccuracy.Precise] asks the user to upgrade to precise location.
 */
@androidx.annotation.MainThread
@androidx.annotation.CheckResult
public suspend fun PermissionManager.requestLocation(
    desiredAccuracy: LocationAccuracy = LocationAccuracy.Precise,
): LocationPermissionResult =
    requestMultiple(
        PermissionPresets.location(precise = desiredAccuracy == LocationAccuracy.Precise)
    ).toLocationPermissionResult()

/**
 * Returns the current foreground location permission state without showing a dialog.
 *
 * Pass [LocationAccuracy.Coarse] to query only `ACCESS_COARSE_LOCATION` (for apps that do not
 * declare `ACCESS_FINE_LOCATION`).
 */
public fun PermissionManager.getLocationPermissionState(
    desiredAccuracy: LocationAccuracy = LocationAccuracy.Precise,
): LocationPermissionResult =
    getPermissionStates(
        PermissionPresets.location(precise = desiredAccuracy == LocationAccuracy.Precise)
    ).toLocationPermissionResult()

private fun Map<String, PermissionResult>.toLocationPermissionResult(): LocationPermissionResult {
    if (this[Manifest.permission.ACCESS_FINE_LOCATION] is PermissionResult.Granted) {
        return LocationPermissionResult.Precise
    }
    if (this[Manifest.permission.ACCESS_COARSE_LOCATION] is PermissionResult.Granted) {
        return LocationPermissionResult.Approximate
    }
    val denied = values.filterIsInstance<PermissionResult.Denied>()
    return LocationPermissionResult.Denied(
        canRequestAgain = denied.any { it.canRequestAgain },
        shouldShowRationale = denied.any { it.shouldShowRationale },
    )
}
