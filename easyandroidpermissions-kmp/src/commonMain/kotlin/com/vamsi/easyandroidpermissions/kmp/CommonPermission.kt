package com.vamsi.easyandroidpermissions.kmp

/**
 * Cross-platform runtime permissions supported across Android and iOS.
 */
public enum class CommonPermission {
    /** Camera capture permission (`CAMERA` on Android, `AVMediaTypeVideo` on iOS). */
    Camera,

    /** Audio recording permission (`RECORD_AUDIO` on Android, `AVMediaTypeAudio` on iOS). */
    Microphone,

    /**
     * Precise foreground location permission (`ACCESS_FINE_LOCATION` + `ACCESS_COARSE_LOCATION`
     * on Android, `CLLocationManager` when-in-use with full accuracy on iOS).
     */
    LocationPrecise,

    /**
     * Approximate foreground location permission (`ACCESS_COARSE_LOCATION` on Android,
     * `CLLocationManager` when-in-use on iOS).
     */
    LocationCoarse,

    /**
     * Photo and video library read access (`READ_MEDIA_IMAGES`/`VIDEO`/`VISUAL_USER_SELECTED` on
     * Android, `PHPhotoLibrary` on iOS). Supports [CommonPermissionResult.Partial] when the user
     * chooses limited/selected photo access.
     */
    Gallery,

    /**
     * User notification permission (`POST_NOTIFICATIONS` on Android 13+, `UNUserNotificationCenter`
     * on iOS).
     */
    Notifications,
}

/**
 * Outcome of a cross-platform permission request or status check.
 */
public sealed interface CommonPermissionResult {

    /** Full access is currently granted. */
    public data object Granted : CommonPermissionResult

    /**
     * Limited or partial access is currently granted, such as Android 14+ selected photos,
     * iOS `PHAuthorizationStatusLimited`, or approximate location when precise location was requested.
     */
    public data object Partial : CommonPermissionResult

    /**
     * Access is currently denied.
     *
     * @param canRequestAgain True when the operating system dialog can still be shown.
     * @param shouldShowRationale True when the platform recommends explaining why access is needed
     *   before requesting again (Android-specific; always `false` on iOS).
     */
    public data class Denied(
        val canRequestAgain: Boolean,
        val shouldShowRationale: Boolean = false,
    ) : CommonPermissionResult
}

/** True when [CommonPermissionResult.Granted]. */
public val CommonPermissionResult.isGranted: Boolean
    get() = this is CommonPermissionResult.Granted

/** True when [CommonPermissionResult.Granted] or [CommonPermissionResult.Partial]. */
public val CommonPermissionResult.isGrantedOrPartial: Boolean
    get() = this is CommonPermissionResult.Granted || this is CommonPermissionResult.Partial
