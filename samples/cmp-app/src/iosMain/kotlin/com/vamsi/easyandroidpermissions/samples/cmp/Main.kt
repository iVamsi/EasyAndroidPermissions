package com.vamsi.easyandroidpermissions.samples.cmp

import androidx.compose.ui.window.ComposeUIViewController
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.autoreleasepool
import kotlinx.cinterop.cstr
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.toCValues
import platform.Foundation.NSStringFromClass
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationDelegateProtocol
import platform.UIKit.UIApplicationDelegateProtocolMeta
import platform.UIKit.UIApplicationMain
import platform.UIKit.UIResponder
import platform.UIKit.UIResponderMeta
import platform.UIKit.UIScene
import platform.UIKit.UISceneConfiguration
import platform.UIKit.UISceneConnectionOptions
import platform.UIKit.UISceneSession
import platform.UIKit.UIWindow
import platform.UIKit.UIWindowScene
import platform.UIKit.UIWindowSceneDelegateProtocol
import platform.UIKit.UIWindowSceneDelegateProtocolMeta

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
fun main() {
    val args = emptyArray<String>()
    memScoped {
        val argc = args.size + 1
        val argv = (arrayOf("EasyPermissionsCmpApp") + args).map { it.cstr.ptr }.toCValues()
        autoreleasepool {
            UIApplicationMain(argc, argv, null, NSStringFromClass(CmpAppDelegate))
        }
    }
}

@OptIn(BetaInteropApi::class, ExperimentalForeignApi::class)
class CmpAppDelegate @OverrideInit constructor() : UIResponder(), UIApplicationDelegateProtocol {
    companion object : UIResponderMeta(), UIApplicationDelegateProtocolMeta

    override fun application(
        application: UIApplication,
        configurationForConnectingSceneSession: UISceneSession,
        options: UISceneConnectionOptions,
    ): UISceneConfiguration {
        val config = UISceneConfiguration(
            name = "Default Configuration",
            sessionRole = configurationForConnectingSceneSession.role,
        )
        config.delegateClass = CmpSceneDelegate
        return config
    }
}

@OptIn(BetaInteropApi::class, ExperimentalForeignApi::class)
class CmpSceneDelegate @OverrideInit constructor() : UIResponder(), UIWindowSceneDelegateProtocol {
    companion object : UIResponderMeta(), UIWindowSceneDelegateProtocolMeta

    private var _window: UIWindow? = null

    override fun window(): UIWindow? = _window

    override fun setWindow(window: UIWindow?) {
        _window = window
    }

    override fun scene(
        scene: UIScene,
        willConnectToSession: UISceneSession,
        options: UISceneConnectionOptions,
    ) {
        val windowScene = scene as? UIWindowScene ?: return
        val window = UIWindow(windowScene = windowScene)
        window.rootViewController = ComposeUIViewController {
            PermissionsCmpApp(platformName = "iOS")
        }
        setWindow(window)
        window.makeKeyAndVisible()
    }
}
