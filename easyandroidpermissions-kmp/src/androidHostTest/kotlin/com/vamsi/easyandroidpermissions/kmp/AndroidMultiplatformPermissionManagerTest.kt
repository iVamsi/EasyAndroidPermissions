package com.vamsi.easyandroidpermissions.kmp

import android.Manifest
import android.provider.Settings
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.vamsi.easyandroidpermissions.PermissionManager
import com.vamsi.easyandroidpermissions.PermissionResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AndroidMultiplatformPermissionManagerTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `maps camera and microphone states and requests`() = runTest {
        val delegate = FakeAndroidPermissionManager(
            states = mutableMapOf(
                Manifest.permission.CAMERA to PermissionResult.Granted,
                Manifest.permission.RECORD_AUDIO to PermissionResult.Denied(
                    canRequestAgain = true,
                    shouldShowRationale = true,
                ),
            ),
            requestOutcomes = mutableMapOf(
                Manifest.permission.RECORD_AUDIO to PermissionResult.Granted,
            ),
        )
        val manager = delegate.asMultiplatform { RuntimeEnvironment.getApplication() }

        assertEquals(CommonPermissionResult.Granted, manager.getPermissionState(CommonPermission.Camera))
        assertEquals(
            CommonPermissionResult.Denied(canRequestAgain = true, shouldShowRationale = true),
            manager.getPermissionState(CommonPermission.Microphone),
        )

        val micResult = manager.request(CommonPermission.Microphone)
        assertEquals(CommonPermissionResult.Granted, micResult)
        assertEquals(CommonPermissionResult.Granted, manager.permissionStates.value[CommonPermission.Microphone])
    }

    @Test
    fun `maps gallery full, partial, and denied states on Android 14`() = runTest {
        val delegate = FakeAndroidPermissionManager(
            states = mutableMapOf(
                Manifest.permission.READ_MEDIA_IMAGES to PermissionResult.Denied(
                    canRequestAgain = true,
                    shouldShowRationale = false,
                ),
                Manifest.permission.READ_MEDIA_VIDEO to PermissionResult.Denied(
                    canRequestAgain = true,
                    shouldShowRationale = false,
                ),
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED to PermissionResult.Granted,
            ),
        )
        val manager = delegate.asMultiplatform { RuntimeEnvironment.getApplication() }

        assertEquals(CommonPermissionResult.Partial, manager.getPermissionState(CommonPermission.Gallery))

        delegate.states[Manifest.permission.READ_MEDIA_IMAGES] = PermissionResult.Granted
        delegate.states[Manifest.permission.READ_MEDIA_VIDEO] = PermissionResult.Granted
        assertEquals(CommonPermissionResult.Granted, manager.getPermissionState(CommonPermission.Gallery))

        delegate.states[Manifest.permission.READ_MEDIA_IMAGES] = PermissionResult.Denied(
            canRequestAgain = false,
            shouldShowRationale = false,
        )
        delegate.states[Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED] = PermissionResult.Denied(
            canRequestAgain = false,
            shouldShowRationale = false,
        )
        assertEquals(
            CommonPermissionResult.Denied(canRequestAgain = false, shouldShowRationale = false),
            manager.getPermissionState(CommonPermission.Gallery),
        )
    }

    @Test
    fun `maps granular location for precise and coarse requests`() = runTest {
        val delegate = FakeAndroidPermissionManager(
            states = mutableMapOf(
                Manifest.permission.ACCESS_FINE_LOCATION to PermissionResult.Denied(
                    canRequestAgain = true,
                    shouldShowRationale = false,
                ),
                Manifest.permission.ACCESS_COARSE_LOCATION to PermissionResult.Granted,
            ),
        )
        val manager = delegate.asMultiplatform { RuntimeEnvironment.getApplication() }

        assertEquals(
            CommonPermissionResult.Partial,
            manager.getPermissionState(CommonPermission.LocationPrecise),
        )
        assertEquals(
            CommonPermissionResult.Granted,
            manager.getPermissionState(CommonPermission.LocationCoarse),
        )

        delegate.states[Manifest.permission.ACCESS_FINE_LOCATION] = PermissionResult.Granted
        assertEquals(
            CommonPermissionResult.Granted,
            manager.getPermissionState(CommonPermission.LocationPrecise),
        )
    }

    @Test
    fun `requests POST_NOTIFICATIONS on Android 13 and later`() = runTest {
        val delegate = FakeAndroidPermissionManager(
            states = mutableMapOf(
                Manifest.permission.POST_NOTIFICATIONS to PermissionResult.Denied(
                    canRequestAgain = true,
                    shouldShowRationale = false,
                ),
            ),
            requestOutcomes = mutableMapOf(
                Manifest.permission.POST_NOTIFICATIONS to PermissionResult.Granted,
            ),
        )
        val manager = delegate.asMultiplatform { RuntimeEnvironment.getApplication() }

        assertEquals(
            CommonPermissionResult.Denied(canRequestAgain = true, shouldShowRationale = false),
            manager.getPermissionState(CommonPermission.Notifications),
        )
        assertEquals(CommonPermissionResult.Granted, manager.request(CommonPermission.Notifications))
    }

    @Test
    @Config(sdk = [32])
    fun `checks notification manager on Android 12 and earlier`() = runTest {
        val delegate = FakeAndroidPermissionManager()
        val manager = delegate.asMultiplatform { RuntimeEnvironment.getApplication() }

        assertEquals(CommonPermissionResult.Granted, manager.getPermissionState(CommonPermission.Notifications))
        assertEquals(CommonPermissionResult.Granted, manager.request(CommonPermission.Notifications))
    }

    @Test
    fun `requestMultiple deduplicates permissions and preserves results`() = runTest {
        val delegate = FakeAndroidPermissionManager(
            requestOutcomes = mutableMapOf(
                Manifest.permission.CAMERA to PermissionResult.Granted,
                Manifest.permission.RECORD_AUDIO to PermissionResult.Denied(
                    canRequestAgain = false,
                    shouldShowRationale = false,
                ),
            ),
        )
        val manager = delegate.asMultiplatform { RuntimeEnvironment.getApplication() }

        val results = manager.requestMultiple(
            listOf(CommonPermission.Camera, CommonPermission.Microphone, CommonPermission.Camera)
        )

        assertEquals(2, results.size)
        assertEquals(CommonPermissionResult.Granted, results[CommonPermission.Camera])
        assertEquals(
            CommonPermissionResult.Denied(canRequestAgain = false, shouldShowRationale = false),
            results[CommonPermission.Microphone],
        )
    }

    @Test
    fun `openAppSettings starts application details settings intent`() {
        val app = RuntimeEnvironment.getApplication()
        val manager = FakeAndroidPermissionManager().asMultiplatform { app }

        manager.openAppSettings()

        val started = shadowOf(app).nextStartedActivity
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, started.action)
    }

    @Test
    fun `rememberCommonPermissionState and CommonPermissionRequired reflect platform state`() {
        val app = RuntimeEnvironment.getApplication()
        shadowOf(app).grantPermissions(Manifest.permission.CAMERA)

        lateinit var cameraState: CommonPermissionState
        lateinit var micState: CommonPermissionState
        var cameraBranch = ""
        var micBranch = ""

        composeRule.setContent {
            val manager = rememberMultiplatformPermissionManager()
            cameraState = rememberCommonPermissionState(CommonPermission.Camera, manager = manager)
            micState = rememberCommonPermissionState(CommonPermission.Microphone, manager = manager)

            CommonPermissionRequired(
                permission = CommonPermission.Camera,
                manager = manager,
                onGranted = { cameraBranch = "granted" },
                onRationale = { _, _ -> cameraBranch = "rationale" },
                onDenied = { _, _ -> cameraBranch = "denied" },
            )
            CommonPermissionRequired(
                permission = CommonPermission.Microphone,
                manager = manager,
                onGranted = { micBranch = "granted" },
                onRationale = { _, _ -> micBranch = "rationale" },
                onDenied = { _, _ -> micBranch = "denied" },
            )
        }
        composeRule.waitForIdle()

        assertTrue(cameraState.isGranted)
        assertFalse(micState.isGranted)
        assertEquals("granted", cameraBranch)
        assertEquals("rationale", micBranch)
    }

    @Test
    fun `CommonPermissionRequired renders onPartial when provided and falls back to onGranted otherwise`() {
        val delegate = FakeAndroidPermissionManager(
            states = mutableMapOf(
                Manifest.permission.READ_MEDIA_IMAGES to PermissionResult.Denied(
                    canRequestAgain = true,
                    shouldShowRationale = false,
                ),
                Manifest.permission.READ_MEDIA_VIDEO to PermissionResult.Denied(
                    canRequestAgain = true,
                    shouldShowRationale = false,
                ),
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED to PermissionResult.Granted,
            ),
        )
        val manager = delegate.asMultiplatform { RuntimeEnvironment.getApplication() }
        var withPartialBranch = ""
        var fallbackBranch = ""

        composeRule.setContent {
            CommonPermissionRequired(
                permission = CommonPermission.Gallery,
                manager = manager,
                onGranted = { withPartialBranch = "granted" },
                onPartial = { withPartialBranch = "partial" },
                onRationale = { _, _ -> withPartialBranch = "rationale" },
                onDenied = { _, _ -> withPartialBranch = "denied" },
            )
            CommonPermissionRequired(
                permission = CommonPermission.Gallery,
                manager = manager,
                onGranted = { fallbackBranch = "granted" },
                onRationale = { _, _ -> fallbackBranch = "rationale" },
                onDenied = { _, _ -> fallbackBranch = "denied" },
            )
        }
        composeRule.waitForIdle()

        assertEquals("partial", withPartialBranch)
        assertEquals("granted", fallbackBranch)
    }
}

private class FakeAndroidPermissionManager(
    val states: MutableMap<String, PermissionResult> = mutableMapOf(),
    val requestOutcomes: MutableMap<String, PermissionResult> = mutableMapOf(),
) : PermissionManager {

    private val _permissionStates = MutableStateFlow<Map<String, PermissionResult>>(states.toMap())
    override val permissionStates: StateFlow<Map<String, PermissionResult>> =
        _permissionStates.asStateFlow()

    override suspend fun request(permission: String): PermissionResult {
        val result = requestOutcomes[permission]
            ?: states[permission]
            ?: PermissionResult.Denied(canRequestAgain = true, shouldShowRationale = false)
        states[permission] = result
        _permissionStates.value = states.toMap()
        return result
    }

    override suspend fun requestMultiple(permissions: List<String>): Map<String, PermissionResult> {
        val results = permissions.associateWith { permission ->
            val result = requestOutcomes[permission]
                ?: states[permission]
                ?: PermissionResult.Denied(canRequestAgain = true, shouldShowRationale = false)
            states[permission] = result
            result
        }
        _permissionStates.value = states.toMap()
        return results
    }

    override fun getPermissionState(permission: String): PermissionResult =
        states[permission] ?: PermissionResult.Denied(canRequestAgain = true, shouldShowRationale = false)

    override fun getPermissionStates(permissions: List<String>): Map<String, PermissionResult> =
        permissions.associateWith { getPermissionState(it) }

    override fun shouldShowRationale(permission: String): Boolean =
        (states[permission] as? PermissionResult.Denied)?.shouldShowRationale == true
}
