package com.vamsi.easyandroidpermissions

import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LocalNetworkPermissionTest {

    private val permissionStates = mutableMapOf<String, Int>()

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
            )
        )
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    @Test
    fun `requestLocalNetwork and getLocalNetworkState return Granted on Android 16 without dialog`() = runTest {
        assertEquals(PermissionResult.Granted, manager.getLocalNetworkState())
        assertEquals(PermissionResult.Granted, manager.requestLocalNetwork())
        assertNull(caller.lastSinglePermission)
    }

    @Test
    @Config(sdk = [34])
    fun `requestLocalNetwork returns Granted on Android 14 without dialog`() = runTest {
        assertEquals(PermissionResult.Granted, manager.getLocalNetworkState())
        assertEquals(PermissionResult.Granted, manager.requestLocalNetwork())
        assertNull(caller.lastSinglePermission)
    }

    @Test
    fun `requestLocalNetwork requests ACCESS_LOCAL_NETWORK on Android 17+`() = runTest {
        val previousSdk = Build.VERSION.SDK_INT
        ReflectionHelpers.setStaticField(Build.VERSION::class.java, "SDK_INT", Build.VERSION_CODES.CINNAMON_BUN)
        try {
            assertTrue(manager.getLocalNetworkState() is PermissionResult.Denied)

            val attempt = async(start = CoroutineStart.UNDISPATCHED) {
                manager.requestLocalNetwork()
            }
            assertEquals(PermissionPresets.localNetwork(), caller.lastSinglePermission)

            caller.dispatchSingleResult(true)
            assertEquals(PermissionResult.Granted, attempt.await())
        } finally {
            ReflectionHelpers.setStaticField(Build.VERSION::class.java, "SDK_INT", previousSdk)
        }
    }

    @Test
    fun `requestLocalNetwork returns Denied when user rejects on Android 17+`() = runTest {
        val previousSdk = Build.VERSION.SDK_INT
        ReflectionHelpers.setStaticField(Build.VERSION::class.java, "SDK_INT", Build.VERSION_CODES.CINNAMON_BUN)
        try {
            val attempt = async(start = CoroutineStart.UNDISPATCHED) {
                manager.requestLocalNetwork()
            }
            caller.dispatchSingleResult(false)

            val result = attempt.await() as PermissionResult.Denied
            assertTrue(result.canRequestAgain)
        } finally {
            ReflectionHelpers.setStaticField(Build.VERSION::class.java, "SDK_INT", previousSdk)
        }
    }
}
