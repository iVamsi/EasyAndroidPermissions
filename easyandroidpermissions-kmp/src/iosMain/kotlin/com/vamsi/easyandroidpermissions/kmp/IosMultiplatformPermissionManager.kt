package com.vamsi.easyandroidpermissions.kmp

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import platform.AVFoundation.AVAuthorizationStatus
import platform.AVFoundation.AVAuthorizationStatusAuthorized
import platform.AVFoundation.AVAuthorizationStatusDenied
import platform.AVFoundation.AVAuthorizationStatusNotDetermined
import platform.AVFoundation.AVAuthorizationStatusRestricted
import platform.AVFoundation.AVCaptureDevice
import platform.AVFoundation.AVMediaTypeAudio
import platform.AVFoundation.AVMediaTypeVideo
import platform.AVFoundation.authorizationStatusForMediaType
import platform.AVFoundation.requestAccessForMediaType
import platform.CoreLocation.CLAccuracyAuthorization
import platform.CoreLocation.CLAuthorizationStatus
import platform.CoreLocation.CLLocationManager
import platform.CoreLocation.CLLocationManagerDelegateProtocol
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedAlways
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedWhenInUse
import platform.CoreLocation.kCLAuthorizationStatusDenied
import platform.CoreLocation.kCLAuthorizationStatusNotDetermined
import platform.CoreLocation.kCLAuthorizationStatusRestricted
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSURL
import platform.Photos.PHAccessLevelReadWrite
import platform.Photos.PHAuthorizationStatus
import platform.Photos.PHAuthorizationStatusAuthorized
import platform.Photos.PHAuthorizationStatusDenied
import platform.Photos.PHAuthorizationStatusLimited
import platform.Photos.PHAuthorizationStatusNotDetermined
import platform.Photos.PHAuthorizationStatusRestricted
import platform.Photos.PHPhotoLibrary
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationDidBecomeActiveNotification
import platform.UIKit.UIApplicationOpenSettingsURLString
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionBadge
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNAuthorizationStatus
import platform.UserNotifications.UNAuthorizationStatusAuthorized
import platform.UserNotifications.UNAuthorizationStatusDenied
import platform.UserNotifications.UNAuthorizationStatusEphemeral
import platform.UserNotifications.UNAuthorizationStatusNotDetermined
import platform.UserNotifications.UNAuthorizationStatusProvisional
import platform.UserNotifications.UNUserNotificationCenter
import platform.darwin.NSObject
import platform.darwin.NSObjectProtocol
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import kotlin.coroutines.resume

/**
 * Creates a standalone iOS [MultiplatformPermissionManager] backed by Apple's native frameworks
 * (`AVFoundation`, `CoreLocation`, `Photos`, and `UserNotifications`).
 *
 * Call [IosMultiplatformPermissionManager.dispose] if you manage its lifecycle manually outside
 * Compose so the foreground observer is unregistered.
 */
public fun createIosPermissionManager(): IosMultiplatformPermissionManager =
    IosMultiplatformPermissionManager()

@Composable
public actual fun rememberMultiplatformPermissionManager(): MultiplatformPermissionManager {
    val manager = remember { IosMultiplatformPermissionManager() }
    DisposableEffect(manager) {
        onDispose {
            manager.dispose()
        }
    }
    return manager
}

/**
 * iOS implementation of [MultiplatformPermissionManager].
 *
 * Automatically refreshes tracked permissions when the app becomes active again (for example,
 * after the user toggles permissions in the iOS Settings app).
 */
public class IosMultiplatformPermissionManager internal constructor() : MultiplatformPermissionManager {

    private val requestMutex = Mutex()
    private val trackedPermissions = mutableSetOf<CommonPermission>()
    private val _permissionStates = MutableStateFlow<Map<CommonPermission, CommonPermissionResult>>(emptyMap())

    // Retain active delegate and manager during an in-flight CoreLocation request so ARC does not release them.
    private var activeLocationManager: CLLocationManager? = null
    private var activeLocationDelegate: LocationAuthorizationDelegate? = null

    private var activeObserver: NSObjectProtocol? = NSNotificationCenter.defaultCenter.addObserverForName(
        name = UIApplicationDidBecomeActiveNotification,
        `object` = null,
        queue = NSOperationQueue.mainQueue,
    ) { _ ->
        refreshTrackedPermissions()
    }

    override val permissionStates: StateFlow<Map<CommonPermission, CommonPermissionResult>> =
        _permissionStates.asStateFlow()

    override suspend fun request(permission: CommonPermission): CommonPermissionResult =
        requestMutex.withLock {
            val result = when (permission) {
                CommonPermission.Camera -> requestAvMedia(AVMediaTypeVideo)
                CommonPermission.Microphone -> requestAvMedia(AVMediaTypeAudio)
                CommonPermission.Gallery -> requestGallery()
                CommonPermission.LocationPrecise -> requestLocation(precise = true)
                CommonPermission.LocationCoarse -> requestLocation(precise = false)
                CommonPermission.Notifications -> requestNotifications()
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
        val state = when (permission) {
            CommonPermission.Camera ->
                mapAvAuthorizationStatus(AVCaptureDevice.authorizationStatusForMediaType(AVMediaTypeVideo))

            CommonPermission.Microphone ->
                mapAvAuthorizationStatus(AVCaptureDevice.authorizationStatusForMediaType(AVMediaTypeAudio))

            CommonPermission.Gallery ->
                mapPhotoAuthorizationStatus(PHPhotoLibrary.authorizationStatusForAccessLevel(PHAccessLevelReadWrite))

            CommonPermission.LocationPrecise ->
                currentLocationState(precise = true)

            CommonPermission.LocationCoarse ->
                currentLocationState(precise = false)

            CommonPermission.Notifications -> {
                refreshNotificationsAsync()
                _permissionStates.value[CommonPermission.Notifications]
                    ?: CommonPermissionResult.Denied(canRequestAgain = true)
            }
        }
        recordState(permission, state)
        return state
    }

    override fun openAppSettings() {
        dispatch_async(dispatch_get_main_queue()) {
            val url = NSURL.URLWithString(UIApplicationOpenSettingsURLString) ?: return@dispatch_async
            UIApplication.sharedApplication.openURL(
                url = url,
                options = emptyMap<Any?, Any>(),
                completionHandler = null,
            )
        }
    }

    /**
     * Unregisters the `UIApplicationDidBecomeActiveNotification` observer.
     */
    public fun dispose() {
        activeObserver?.let { observer ->
            NSNotificationCenter.defaultCenter.removeObserver(observer)
            activeObserver = null
        }
        activeLocationManager?.delegate = null
        activeLocationManager = null
        activeLocationDelegate = null
    }

    private suspend fun requestAvMedia(mediaType: String?): CommonPermissionResult {
        val current = mapAvAuthorizationStatus(AVCaptureDevice.authorizationStatusForMediaType(mediaType))
        if (current is CommonPermissionResult.Granted ||
            (current is CommonPermissionResult.Denied && !current.canRequestAgain)
        ) {
            return current
        }
        return suspendCancellableCoroutine { cont ->
            AVCaptureDevice.requestAccessForMediaType(mediaType) { granted ->
                val result = if (granted) {
                    CommonPermissionResult.Granted
                } else {
                    CommonPermissionResult.Denied(canRequestAgain = false)
                }
                dispatch_async(dispatch_get_main_queue()) {
                    if (cont.isActive) {
                        cont.resume(result)
                    }
                }
            }
        }
    }

    private suspend fun requestGallery(): CommonPermissionResult {
        val current = mapPhotoAuthorizationStatus(
            PHPhotoLibrary.authorizationStatusForAccessLevel(PHAccessLevelReadWrite)
        )
        if (current is CommonPermissionResult.Granted ||
            current is CommonPermissionResult.Partial ||
            (current is CommonPermissionResult.Denied && !current.canRequestAgain)
        ) {
            return current
        }
        return suspendCancellableCoroutine { cont ->
            PHPhotoLibrary.requestAuthorizationForAccessLevel(PHAccessLevelReadWrite) { status ->
                val result = mapPhotoAuthorizationStatus(status)
                dispatch_async(dispatch_get_main_queue()) {
                    if (cont.isActive) {
                        cont.resume(result)
                    }
                }
            }
        }
    }

    private fun currentLocationState(precise: Boolean): CommonPermissionResult {
        val manager = CLLocationManager()
        return mapLocationAuthorizationStatus(
            status = manager.authorizationStatus,
            accuracy = manager.accuracyAuthorization,
            precise = precise,
        )
    }

    private suspend fun requestLocation(precise: Boolean): CommonPermissionResult {
        val current = currentLocationState(precise)
        if (current is CommonPermissionResult.Granted ||
            current is CommonPermissionResult.Partial ||
            (current is CommonPermissionResult.Denied && !current.canRequestAgain)
        ) {
            return current
        }

        return suspendCancellableCoroutine { cont ->
            dispatch_async(dispatch_get_main_queue()) {
                val manager = CLLocationManager()
                val immediate = mapLocationAuthorizationStatus(
                    status = manager.authorizationStatus,
                    accuracy = manager.accuracyAuthorization,
                    precise = precise,
                )
                if (manager.authorizationStatus != kCLAuthorizationStatusNotDetermined) {
                    if (cont.isActive) cont.resume(immediate)
                    return@dispatch_async
                }

                var resumed = false
                val delegate = LocationAuthorizationDelegate { updatedManager ->
                    val updatedStatus = updatedManager.authorizationStatus
                    if (updatedStatus == kCLAuthorizationStatusNotDetermined || resumed) {
                        return@LocationAuthorizationDelegate
                    }
                    resumed = true
                    updatedManager.delegate = null
                    activeLocationManager = null
                    activeLocationDelegate = null
                    val result = mapLocationAuthorizationStatus(
                        status = updatedStatus,
                        accuracy = updatedManager.accuracyAuthorization,
                        precise = precise,
                    )
                    if (cont.isActive) {
                        cont.resume(result)
                    }
                }

                activeLocationManager = manager
                activeLocationDelegate = delegate
                manager.delegate = delegate

                cont.invokeOnCancellation {
                    dispatch_async(dispatch_get_main_queue()) {
                        manager.delegate = null
                        if (activeLocationManager === manager) {
                            activeLocationManager = null
                            activeLocationDelegate = null
                        }
                    }
                }

                manager.requestWhenInUseAuthorization()
            }
        }
    }

    private suspend fun requestNotifications(): CommonPermissionResult {
        val center = UNUserNotificationCenter.currentNotificationCenter()
        val currentStatus = suspendCancellableCoroutine { cont ->
            center.getNotificationSettingsWithCompletionHandler { settings ->
                val status = settings?.authorizationStatus ?: UNAuthorizationStatusNotDetermined
                dispatch_async(dispatch_get_main_queue()) {
                    if (cont.isActive) {
                        cont.resume(status)
                    }
                }
            }
        }
        val mapped = mapNotificationAuthorizationStatus(currentStatus)
        if (mapped is CommonPermissionResult.Granted ||
            (mapped is CommonPermissionResult.Denied && !mapped.canRequestAgain)
        ) {
            return mapped
        }

        val options = UNAuthorizationOptionAlert or UNAuthorizationOptionBadge or UNAuthorizationOptionSound
        return suspendCancellableCoroutine { cont ->
            center.requestAuthorizationWithOptions(options) { granted, _ ->
                val result = if (granted) {
                    CommonPermissionResult.Granted
                } else {
                    CommonPermissionResult.Denied(canRequestAgain = false)
                }
                dispatch_async(dispatch_get_main_queue()) {
                    if (cont.isActive) {
                        cont.resume(result)
                    }
                }
            }
        }
    }

    private fun refreshNotificationsAsync() {
        UNUserNotificationCenter.currentNotificationCenter()
            .getNotificationSettingsWithCompletionHandler { settings ->
                val status = settings?.authorizationStatus ?: UNAuthorizationStatusNotDetermined
                val mapped = mapNotificationAuthorizationStatus(status)
                dispatch_async(dispatch_get_main_queue()) {
                    recordState(CommonPermission.Notifications, mapped)
                }
            }
    }

    private fun refreshTrackedPermissions() {
        val tracked = trackedPermissions.toList()
        for (permission in tracked) {
            if (permission == CommonPermission.Notifications) {
                refreshNotificationsAsync()
            } else {
                getPermissionState(permission)
            }
        }
    }

    private fun recordState(permission: CommonPermission, result: CommonPermissionResult) {
        trackedPermissions.add(permission)
        val current = _permissionStates.value
        if (current[permission] != result) {
            _permissionStates.value = current + (permission to result)
        }
    }
}

private class LocationAuthorizationDelegate(
    private val onAuthorizationChanged: (CLLocationManager) -> Unit,
) : NSObject(), CLLocationManagerDelegateProtocol {
    override fun locationManagerDidChangeAuthorization(manager: CLLocationManager) {
        onAuthorizationChanged(manager)
    }
}

internal fun mapAvAuthorizationStatus(status: AVAuthorizationStatus): CommonPermissionResult = when (status) {
    AVAuthorizationStatusAuthorized -> CommonPermissionResult.Granted
    AVAuthorizationStatusNotDetermined -> CommonPermissionResult.Denied(canRequestAgain = true)
    AVAuthorizationStatusDenied,
    AVAuthorizationStatusRestricted,
    -> CommonPermissionResult.Denied(canRequestAgain = false)

    else -> CommonPermissionResult.Denied(canRequestAgain = false)
}

internal fun mapPhotoAuthorizationStatus(status: PHAuthorizationStatus): CommonPermissionResult = when (status) {
    PHAuthorizationStatusAuthorized -> CommonPermissionResult.Granted
    PHAuthorizationStatusLimited -> CommonPermissionResult.Partial
    PHAuthorizationStatusNotDetermined -> CommonPermissionResult.Denied(canRequestAgain = true)
    PHAuthorizationStatusDenied,
    PHAuthorizationStatusRestricted,
    -> CommonPermissionResult.Denied(canRequestAgain = false)

    else -> CommonPermissionResult.Denied(canRequestAgain = false)
}

internal fun mapLocationAuthorizationStatus(
    status: CLAuthorizationStatus,
    accuracy: CLAccuracyAuthorization,
    precise: Boolean,
): CommonPermissionResult = when (status) {
    kCLAuthorizationStatusAuthorizedAlways,
    kCLAuthorizationStatusAuthorizedWhenInUse,
    -> {
        if (!precise || accuracy == CLAccuracyAuthorization.CLAccuracyAuthorizationFullAccuracy) {
            CommonPermissionResult.Granted
        } else {
            CommonPermissionResult.Partial
        }
    }

    kCLAuthorizationStatusNotDetermined -> CommonPermissionResult.Denied(canRequestAgain = true)
    kCLAuthorizationStatusDenied,
    kCLAuthorizationStatusRestricted,
    -> CommonPermissionResult.Denied(canRequestAgain = false)

    else -> CommonPermissionResult.Denied(canRequestAgain = false)
}

internal fun mapNotificationAuthorizationStatus(status: UNAuthorizationStatus): CommonPermissionResult =
    when (status) {
        UNAuthorizationStatusAuthorized,
        UNAuthorizationStatusProvisional,
        UNAuthorizationStatusEphemeral,
        -> CommonPermissionResult.Granted

        UNAuthorizationStatusNotDetermined -> CommonPermissionResult.Denied(canRequestAgain = true)
        UNAuthorizationStatusDenied -> CommonPermissionResult.Denied(canRequestAgain = false)
        else -> CommonPermissionResult.Denied(canRequestAgain = false)
    }
