# EasyAndroidPermissionsIosDemo (Native iOS Xcode App)

This standalone Xcode project is the native iOS counterpart to [`:EasyAndroidPermissionsDemo`](../EasyAndroidPermissionsDemo). It builds and runs a pure SwiftUI application against `:easyandroidpermissions-kmp` (`EasyAndroidPermissions.framework`), demonstrating every cross-platform permission flow from native Swift code.

## Open and run in Xcode

1. Open the Xcode project:
   ```bash
   open EasyAndroidPermissionsIosDemo/EasyAndroidPermissionsIosDemo.xcodeproj
   ```
2. Select the `EasyAndroidPermissionsIosDemo` scheme and an iOS Simulator (for example, iPhone 18 Pro) or a connected iOS device.
3. Press **Run (`Cmd+R`)**.

During build, Xcode automatically runs `./gradlew :easyandroidpermissions-kmp:embedAndSignAppleFrameworkForXcode` via the **Compile EasyAndroidPermissions Kotlin Framework** build phase so any Kotlin changes compile into `EasyAndroidPermissions.framework`.

## Build from command line

```bash
# 1. Link EasyAndroidPermissions.framework for iOS Simulator
./gradlew :easyandroidpermissions-kmp:linkDebugFrameworkIosSimulatorArm64

# 2. Build the Xcode app
xcodebuild -project EasyAndroidPermissionsIosDemo/EasyAndroidPermissionsIosDemo.xcodeproj \
  -scheme EasyAndroidPermissionsIosDemo \
  -configuration Debug \
  -sdk iphonesimulator \
  -derivedDataPath EasyAndroidPermissionsIosDemo/build/DerivedData \
  SKIP_GRADLE_BUILD=YES \
  CODE_SIGNING_ALLOWED=NO \
  build
```

Omit `SKIP_GRADLE_BUILD=YES` if you want `xcodebuild` itself to invoke `:easyandroidpermissions-kmp:embedAndSignAppleFrameworkForXcode`.

## Structure

- [EasyAndroidPermissionsIosDemoApp.swift](EasyAndroidPermissionsIosDemo/EasyAndroidPermissionsIosDemoApp.swift) – App entry point hosting `DemoScreen`
- [PermissionDemoViewModel.swift](EasyAndroidPermissionsIosDemo/PermissionDemoViewModel.swift) – `@MainActor` ObservableObject bridging `EasyPermissionsIos` from `EasyAndroidPermissions.framework`
- [DemoScreen.swift](EasyAndroidPermissionsIosDemo/DemoScreen.swift) – SwiftUI permission showcase covering Camera, Microphone, Precise/Approximate Location, Photos (including Limited/Partial access), Notifications, batch requests, and Settings deep-link
