package com.vamsi.easyandroidpermissions.kmp

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CommonPermissionTest {

    @Test
    fun resultExtensionFlagsMatchResultType() {
        assertTrue(CommonPermissionResult.Granted.isGranted)
        assertTrue(CommonPermissionResult.Granted.isGrantedOrPartial)

        assertFalse(CommonPermissionResult.Partial.isGranted)
        assertTrue(CommonPermissionResult.Partial.isGrantedOrPartial)

        val denied = CommonPermissionResult.Denied(canRequestAgain = true, shouldShowRationale = false)
        assertFalse(denied.isGranted)
        assertFalse(denied.isGrantedOrPartial)
    }

    @Test
    fun getPermissionStatesQueriesEveryRequestedPermission() = runTest {
        val manager = FakeMultiplatformPermissionManager(
            initialStates = mapOf(
                CommonPermission.Camera to CommonPermissionResult.Granted,
                CommonPermission.Gallery to CommonPermissionResult.Partial,
                CommonPermission.Microphone to CommonPermissionResult.Denied(canRequestAgain = false),
            )
        )

        val states = manager.getPermissionStates(
            listOf(CommonPermission.Camera, CommonPermission.Gallery, CommonPermission.Microphone)
        )

        assertEquals(CommonPermissionResult.Granted, states[CommonPermission.Camera])
        assertEquals(CommonPermissionResult.Partial, states[CommonPermission.Gallery])
        assertEquals(
            CommonPermissionResult.Denied(canRequestAgain = false),
            states[CommonPermission.Microphone]
        )
    }

    @Test
    fun requestUpdatesObservablePermissionStates() = runTest {
        val manager = FakeMultiplatformPermissionManager(
            initialStates = mapOf(
                CommonPermission.Camera to CommonPermissionResult.Denied(canRequestAgain = true)
            ),
            requestResults = mapOf(
                CommonPermission.Camera to CommonPermissionResult.Granted
            ),
        )

        val result = manager.request(CommonPermission.Camera)

        assertEquals(CommonPermissionResult.Granted, result)
        assertEquals(CommonPermissionResult.Granted, manager.permissionStates.value[CommonPermission.Camera])
    }
}

private class FakeMultiplatformPermissionManager(
    initialStates: Map<CommonPermission, CommonPermissionResult> = emptyMap(),
    private val requestResults: Map<CommonPermission, CommonPermissionResult> = emptyMap(),
) : MultiplatformPermissionManager {

    private val _permissionStates = MutableStateFlow(initialStates)
    override val permissionStates: StateFlow<Map<CommonPermission, CommonPermissionResult>> =
        _permissionStates.asStateFlow()

    var settingsOpenedCount: Int = 0
        private set

    override suspend fun request(permission: CommonPermission): CommonPermissionResult {
        val result = requestResults[permission]
            ?: _permissionStates.value[permission]
            ?: CommonPermissionResult.Denied(canRequestAgain = true)
        _permissionStates.value = _permissionStates.value + (permission to result)
        return result
    }

    override suspend fun requestMultiple(
        permissions: List<CommonPermission>,
    ): Map<CommonPermission, CommonPermissionResult> =
        permissions.distinct().associateWith { request(it) }

    override fun getPermissionState(permission: CommonPermission): CommonPermissionResult =
        _permissionStates.value[permission] ?: CommonPermissionResult.Denied(canRequestAgain = true)

    override fun openAppSettings() {
        settingsOpenedCount++
    }
}
