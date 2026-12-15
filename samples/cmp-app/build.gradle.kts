import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.kotlin.compose)
}

kotlin {
    android {
        namespace = "com.vamsi.easyandroidpermissions.samples.cmp"
        compileSdk {
            version = release(37) {
                minorApiLevel = 1
            }
        }
        minSdk = 24

        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_21)
        }
    }

    iosArm64()
    iosSimulatorArm64 {
        binaries {
            executable {
                entryPoint = "com.vamsi.easyandroidpermissions.samples.cmp.main"
                freeCompilerArgs += listOf(
                    "-linker-option", "-framework", "-linker-option", "AVFoundation",
                    "-linker-option", "-framework", "-linker-option", "CoreLocation",
                    "-linker-option", "-framework", "-linker-option", "Photos",
                    "-linker-option", "-framework", "-linker-option", "UserNotifications",
                    "-linker-option", "-framework", "-linker-option", "Metal",
                    "-linker-option", "-framework", "-linker-option", "CoreText",
                    "-linker-option", "-framework", "-linker-option", "CoreGraphics",
                    "-linker-option", "-framework", "-linker-option", "QuartzCore",
                    "-linker-option", "-framework", "-linker-option", "UIKit",
                    "-Xbinary=bundleId=com.vamsi.easyandroidpermissions.samples.cmp",
                )
            }
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(libs.easyandroidpermissions.kmp)
            implementation(libs.snapnotify)
            implementation(libs.jetbrains.compose.runtime)
            implementation(libs.jetbrains.compose.foundation)
            implementation(libs.jetbrains.compose.ui)
            implementation(libs.jetbrains.compose.ui.graphics)
            implementation(libs.jetbrains.compose.material3)
        }
    }
}

tasks.matching { it.name == "iosSimulatorArm64Test" }.configureEach {
    enabled = false
}

tasks.register("packageIosSimulatorApp") {
    group = "application"
    description = "Packages the Compose Multiplatform iOS Simulator executable into EasyPermissionsCmpApp.app."
    dependsOn("linkDebugExecutableIosSimulatorArm64")

    val executableFile = layout.buildDirectory.file("bin/iosSimulatorArm64/debugExecutable/cmp-app.kexe")
    val infoPlistFile = layout.projectDirectory.file("iosApp/Info.plist")
    val appBundleDir = layout.buildDirectory.dir("iosApp/EasyPermissionsCmpApp.app")

    inputs.file(executableFile)
    inputs.file(infoPlistFile)
    outputs.dir(appBundleDir)

    doLast {
        val bundleDir = appBundleDir.get().asFile
        bundleDir.mkdirs()
        val targetExec = bundleDir.resolve("EasyPermissionsCmpApp")
        executableFile.get().asFile.copyTo(targetExec, overwrite = true)
        targetExec.setExecutable(true)
        infoPlistFile.asFile.copyTo(bundleDir.resolve("Info.plist"), overwrite = true)
    }
}
