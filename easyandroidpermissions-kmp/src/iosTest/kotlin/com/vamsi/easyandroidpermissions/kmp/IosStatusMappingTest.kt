package com.vamsi.easyandroidpermissions.kmp

import platform.AVFoundation.AVAuthorizationStatusAuthorized
import platform.AVFoundation.AVAuthorizationStatusDenied
import platform.AVFoundation.AVAuthorizationStatusNotDetermined
import platform.AVFoundation.AVAuthorizationStatusRestricted
import platform.CoreLocation.CLAccuracyAuthorization
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedAlways
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedWhenInUse
import platform.CoreLocation.kCLAuthorizationStatusDenied
import platform.CoreLocation.kCLAuthorizationStatusNotDetermined
import platform.CoreLocation.kCLAuthorizationStatusRestricted
import platform.Photos.PHAuthorizationStatusAuthorized
import platform.Photos.PHAuthorizationStatusDenied
import platform.Photos.PHAuthorizationStatusLimited
import platform.Photos.PHAuthorizationStatusNotDetermined
import platform.Photos.PHAuthorizationStatusRestricted
import platform.UserNotifications.UNAuthorizationStatusAuthorized
import platform.UserNotifications.UNAuthorizationStatusDenied
import platform.UserNotifications.UNAuthorizationStatusEphemeral
import platform.UserNotifications.UNAuthorizationStatusNotDetermined
import platform.UserNotifications.UNAuthorizationStatusProvisional
import kotlin.test.Test
import kotlin.test.assertEquals

class IosStatusMappingTest {

    @Test
    fun avAuthorizationStatusMapsCleanly() {
        assertEquals(CommonPermissionResult.Granted, mapAvAuthorizationStatus(AVAuthorizationStatusAuthorized))
        assertEquals(
            CommonPermissionResult.Denied(canRequestAgain = true),
            mapAvAuthorizationStatus(AVAuthorizationStatusNotDetermined),
        )
        assertEquals(
            CommonPermissionResult.Denied(canRequestAgain = false),
            mapAvAuthorizationStatus(AVAuthorizationStatusDenied),
        )
        assertEquals(
            CommonPermissionResult.Denied(canRequestAgain = false),
            mapAvAuthorizationStatus(AVAuthorizationStatusRestricted),
        )
    }

    @Test
    fun photoAuthorizationStatusSupportsLimitedAsPartial() {
        assertEquals(CommonPermissionResult.Granted, mapPhotoAuthorizationStatus(PHAuthorizationStatusAuthorized))
        assertEquals(CommonPermissionResult.Partial, mapPhotoAuthorizationStatus(PHAuthorizationStatusLimited))
        assertEquals(
            CommonPermissionResult.Denied(canRequestAgain = true),
            mapPhotoAuthorizationStatus(PHAuthorizationStatusNotDetermined),
        )
        assertEquals(
            CommonPermissionResult.Denied(canRequestAgain = false),
            mapPhotoAuthorizationStatus(PHAuthorizationStatusDenied),
        )
        assertEquals(
            CommonPermissionResult.Denied(canRequestAgain = false),
            mapPhotoAuthorizationStatus(PHAuthorizationStatusRestricted),
        )
    }

    @Test
    fun locationAuthorizationDistinguishesFullAndReducedAccuracy() {
        val full = CLAccuracyAuthorization.CLAccuracyAuthorizationFullAccuracy
        val reduced = CLAccuracyAuthorization.CLAccuracyAuthorizationReducedAccuracy

        assertEquals(
            CommonPermissionResult.Granted,
            mapLocationAuthorizationStatus(kCLAuthorizationStatusAuthorizedWhenInUse, full, precise = true),
        )
        assertEquals(
            CommonPermissionResult.Partial,
            mapLocationAuthorizationStatus(kCLAuthorizationStatusAuthorizedWhenInUse, reduced, precise = true),
        )
        assertEquals(
            CommonPermissionResult.Granted,
            mapLocationAuthorizationStatus(kCLAuthorizationStatusAuthorizedAlways, reduced, precise = false),
        )
        assertEquals(
            CommonPermissionResult.Denied(canRequestAgain = true),
            mapLocationAuthorizationStatus(kCLAuthorizationStatusNotDetermined, full, precise = true),
        )
        assertEquals(
            CommonPermissionResult.Denied(canRequestAgain = false),
            mapLocationAuthorizationStatus(kCLAuthorizationStatusDenied, full, precise = true),
        )
        assertEquals(
            CommonPermissionResult.Denied(canRequestAgain = false),
            mapLocationAuthorizationStatus(kCLAuthorizationStatusRestricted, full, precise = false),
        )
    }

    @Test
    fun notificationAuthorizationMapsAllStatuses() {
        assertEquals(
            CommonPermissionResult.Granted,
            mapNotificationAuthorizationStatus(UNAuthorizationStatusAuthorized),
        )
        assertEquals(
            CommonPermissionResult.Granted,
            mapNotificationAuthorizationStatus(UNAuthorizationStatusProvisional),
        )
        assertEquals(
            CommonPermissionResult.Granted,
            mapNotificationAuthorizationStatus(UNAuthorizationStatusEphemeral),
        )
        assertEquals(
            CommonPermissionResult.Denied(canRequestAgain = true),
            mapNotificationAuthorizationStatus(UNAuthorizationStatusNotDetermined),
        )
        assertEquals(
            CommonPermissionResult.Denied(canRequestAgain = false),
            mapNotificationAuthorizationStatus(UNAuthorizationStatusDenied),
        )
    }

    @Test
    fun createAndDisposeIosPermissionManagerIsIdempotent() {
        val manager = createIosPermissionManager()
        manager.dispose()
        manager.dispose()

        val bridge = EasyPermissionsIos.create()
        val cancel = bridge.observeStates { _ -> }
        cancel()
        bridge.dispose()
        bridge.dispose()
    }
}
