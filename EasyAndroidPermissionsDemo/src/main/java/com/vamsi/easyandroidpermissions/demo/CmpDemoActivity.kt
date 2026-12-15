package com.vamsi.easyandroidpermissions.demo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.vamsi.easyandroidpermissions.samples.cmp.PermissionsCmpApp

/**
 * Hosts the shared Compose Multiplatform demo screen from `:samples:cmp-app` on Android.
 */
class CmpDemoActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PermissionsCmpApp(platformName = "Android")
        }
    }
}
