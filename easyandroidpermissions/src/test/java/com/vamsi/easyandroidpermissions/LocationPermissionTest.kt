package com.vamsi.easyandroidpermissions

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import com.vamsi.easyandroidpermissions.internal.LifecyclePermissionManager
import com.vamsi.easyandroidpermissions.internal.PermissionHost
import io.mockk.every
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LocationPermissionTest {

    private val permissionStates = mutableMapOf<String, Int>()
    private val rationaleStates = mutableMapOf<String, Boolean>()

    private lateinit var context: Application
    private lateinit var lifecycleOwner: TestLifecycleOwner
    private lateinit var caller: FakeActivityResultCaller
    private lateinit var manager: LifecyclePermissionManager

    @Before
    fun setup() {
        context = RuntimeEnvironment.getApplication()
        lifecycleOwner = TestLifecycleOwner()
        caller = FakeActivityResultCaller()

        mockkStatic(androidx.core.content.ContextCompat::class)
        every { androidx.core.content.ContextCompat.checkSelfPermission(any(), any()) } answers {
            permissionStates[secondArg<String>()] ?: PackageManager.PERMISSION_DENIED
        }

        manager = LifecyclePermissionManager(
            PermissionHost(
                lifecycleOwner = lifecycleOwner,
                activityResultCaller = caller,
                contextProvider = { context as Context },
                rationaleProvider = { permission -> rationaleStates[permission] ?: false },
            )
        )
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    @Test
    fun `requestLocation Precise requests fine and coarse and returns Precise when both granted`() = runTest {
        val attempt = async(start = CoroutineStart.UNDISPATCHED) {
            manager.requestLocation(LocationAccuracy.Precise)
        }

        assertEquals(
            listOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ),
            caller.lastMultiplePermissions,
        )

        caller.dispatchMultipleResult(
            mapOf(
                Manifest.permission.ACCESS_FINE_LOCATION to true,
                Manifest.permission.ACCESS_COARSE_LOCATION to true,
            )
        )

        val result = attempt.await()
        assertEquals(LocationPermissionResult.Precise, result)
        assertTrue(result.isGranted)
        assertTrue(result.isPrecise)
    }

    @Test
    fun `requestLocation Precise returns Approximate when user grants only coarse`() = runTest {
        val attempt = async(start = CoroutineStart.UNDISPATCHED) {
            manager.requestLocation(LocationAccuracy.Precise)
        }

        caller.dispatchMultipleResult(
            mapOf(
                Manifest.permission.ACCESS_FINE_LOCATION to false,
                Manifest.permission.ACCESS_COARSE_LOCATION to true,
            )
        )

        val result = attempt.await()
        assertEquals(LocationPermissionResult.Approximate, result)
        assertTrue(result.isGranted)
        assertFalse(result.isPrecise)
    }

    @Test
    fun `requestLocation Precise upgrades from Approximate to Precise when user accepts`() = runTest {
        permissionStates[Manifest.permission.ACCESS_COARSE_LOCATION] = PackageManager.PERMISSION_GRANTED
        permissionStates[Manifest.permission.ACCESS_FINE_LOCATION] = PackageManager.PERMISSION_DENIED

        val attempt = async(start = CoroutineStart.UNDISPATCHED) {
            manager.requestLocation(LocationAccuracy.Precise)
        }

        assertEquals(
            listOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ),
            caller.lastMultiplePermissions,
        )

        caller.dispatchMultipleResult(
            mapOf(
                Manifest.permission.ACCESS_FINE_LOCATION to true,
                Manifest.permission.ACCESS_COARSE_LOCATION to true,
            )
        )

        assertEquals(LocationPermissionResult.Precise, attempt.await())
    }

    @Test
    fun `requestLocation Precise returns Approximate when user declines upgrade`() = runTest {
        permissionStates[Manifest.permission.ACCESS_COARSE_LOCATION] = PackageManager.PERMISSION_GRANTED
        permissionStates[Manifest.permission.ACCESS_FINE_LOCATION] = PackageManager.PERMISSION_DENIED

        val attempt = async(start = CoroutineStart.UNDISPATCHED) {
            manager.requestLocation(LocationAccuracy.Precise)
        }

        caller.dispatchMultipleResult(
            mapOf(
                Manifest.permission.ACCESS_FINE_LOCATION to false,
                Manifest.permission.ACCESS_COARSE_LOCATION to true,
            )
        )

        assertEquals(LocationPermissionResult.Approximate, attempt.await())
    }

    @Test
    fun `requestLocation Precise returns Denied with rationale and permanent denial tracking`() = runTest {
        rationaleStates[Manifest.permission.ACCESS_FINE_LOCATION] = true

        val firstAttempt = async(start = CoroutineStart.UNDISPATCHED) {
            manager.requestLocation(LocationAccuracy.Precise)
        }
        caller.dispatchMultipleResult(
            mapOf(
                Manifest.permission.ACCESS_FINE_LOCATION to false,
                Manifest.permission.ACCESS_COARSE_LOCATION to false,
            )
        )

        val first = firstAttempt.await() as LocationPermissionResult.Denied
        assertFalse(first.isGranted)
        assertFalse(first.isPrecise)
        assertTrue(first.canRequestAgain)
        assertTrue(first.shouldShowRationale)

        rationaleStates[Manifest.permission.ACCESS_FINE_LOCATION] = false
        val secondAttempt = async(start = CoroutineStart.UNDISPATCHED) {
            manager.requestLocation(LocationAccuracy.Precise)
        }
        caller.dispatchMultipleResult(
            mapOf(
                Manifest.permission.ACCESS_FINE_LOCATION to false,
                Manifest.permission.ACCESS_COARSE_LOCATION to false,
            )
        )

        val second = secondAttempt.await() as LocationPermissionResult.Denied
        assertFalse(second.canRequestAgain)
        assertFalse(second.shouldShowRationale)
    }

    @Test
    fun `requestLocation Coarse requests only coarse permission`() = runTest {
        val attempt = async(start = CoroutineStart.UNDISPATCHED) {
            manager.requestLocation(LocationAccuracy.Coarse)
        }

        assertEquals(
            listOf(Manifest.permission.ACCESS_COARSE_LOCATION),
            caller.lastMultiplePermissions,
        )

        caller.dispatchMultipleResult(
            mapOf(Manifest.permission.ACCESS_COARSE_LOCATION to true)
        )

        val result = attempt.await()
        assertEquals(LocationPermissionResult.Approximate, result)
        assertTrue(result.isGranted)
        assertFalse(result.isPrecise)
    }

    @Test
    fun `getLocationPermissionState reflects current accuracy without launching a dialog`() {
        assertTrue(manager.getLocationPermissionState() is LocationPermissionResult.Denied)
        assertTrue(caller.lastMultiplePermissions.isEmpty())

        permissionStates[Manifest.permission.ACCESS_COARSE_LOCATION] = PackageManager.PERMISSION_GRANTED
        assertEquals(LocationPermissionResult.Approximate, manager.getLocationPermissionState())
        assertEquals(
            LocationPermissionResult.Approximate,
            manager.getLocationPermissionState(LocationAccuracy.Coarse),
        )

        permissionStates[Manifest.permission.ACCESS_FINE_LOCATION] = PackageManager.PERMISSION_GRANTED
        assertEquals(LocationPermissionResult.Precise, manager.getLocationPermissionState())
        assertTrue(caller.lastMultiplePermissions.isEmpty())
    }

    @Test
    fun `interrupted location upgrade preserves Approximate without recording denial`() = runTest {
        permissionStates[Manifest.permission.ACCESS_COARSE_LOCATION] = PackageManager.PERMISSION_GRANTED
        permissionStates[Manifest.permission.ACCESS_FINE_LOCATION] = PackageManager.PERMISSION_DENIED

        val attempt = async(start = CoroutineStart.UNDISPATCHED) {
            manager.requestLocation(LocationAccuracy.Precise)
        }
        caller.dispatchMultipleResult(emptyMap())

        assertEquals(LocationPermissionResult.Approximate, attempt.await())
        val fineState = manager.getPermissionState(Manifest.permission.ACCESS_FINE_LOCATION) as PermissionResult.Denied
        assertTrue(fineState.canRequestAgain)
    }
}
