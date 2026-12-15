import Foundation
import EasyAndroidPermissions

struct PermissionRowItem: Identifiable {
    let id: String
    let permission: CommonPermission
    let title: String
    let subtitle: String
    let systemImage: String
}

enum PermissionDisplayStatus {
    case granted
    case partial
    case deniedCanRequest
    case deniedPermanently

    var label: String {
        switch self {
        case .granted: return "Granted"
        case .partial: return "Partial access"
        case .deniedCanRequest: return "Not granted"
        case .deniedPermanently: return "Denied (Open Settings)"
        }
    }

    init(result: CommonPermissionResult) {
        if result is CommonPermissionResultGranted {
            self = .granted
        } else if result is CommonPermissionResultPartial {
            self = .partial
        } else if let denied = result as? CommonPermissionResultDenied {
            self = denied.canRequestAgain ? .deniedCanRequest : .deniedPermanently
        } else {
            self = .deniedCanRequest
        }
    }
}

@MainActor
final class PermissionDemoViewModel: ObservableObject {
    let items: [PermissionRowItem] = [
        PermissionRowItem(
            id: "camera",
            permission: .camera,
            title: "Camera",
            subtitle: "AVCaptureDevice (AVMediaTypeVideo)",
            systemImage: "camera.fill"
        ),
        PermissionRowItem(
            id: "microphone",
            permission: .microphone,
            title: "Microphone",
            subtitle: "AVCaptureDevice (AVMediaTypeAudio)",
            systemImage: "mic.fill"
        ),
        PermissionRowItem(
            id: "location_precise",
            permission: .locationprecise,
            title: "Location (Precise)",
            subtitle: "CLLocationManager full vs reduced accuracy",
            systemImage: "location.fill"
        ),
        PermissionRowItem(
            id: "location_coarse",
            permission: .locationcoarse,
            title: "Location (Approximate)",
            subtitle: "CLLocationManager when-in-use",
            systemImage: "location.circle"
        ),
        PermissionRowItem(
            id: "gallery",
            permission: .gallery,
            title: "Photos & Videos",
            subtitle: "PHPhotoLibrary (Full & Limited/Partial)",
            systemImage: "photo.on.rectangle.angled"
        ),
        PermissionRowItem(
            id: "notifications",
            permission: .notifications,
            title: "Notifications",
            subtitle: "UNUserNotificationCenter",
            systemImage: "bell.badge.fill"
        ),
    ]

    @Published var statuses: [String: PermissionDisplayStatus] = [:]
    @Published var bannerMessage: String = "Tap any permission to test EasyAndroidPermissions KMP on iOS."
    @Published var isRequestingAll: Bool = false

    private let manager: EasyPermissionsIos
    private var stopObserving: (() -> Void)?

    init() {
        self.manager = EasyPermissionsIos.companion.create()
        self.stopObserving = manager.observeStates { [weak self] stateMap in
            Task { @MainActor in
                self?.applyStateMap(stateMap)
            }
        }
        refreshAll()
    }

    deinit {
        stopObserving?()
        manager.dispose()
    }

    func refreshAll() {
        for item in items {
            let result = manager.getPermissionState(permission: item.permission)
            statuses[item.id] = PermissionDisplayStatus(result: result)
        }
    }

    func request(_ item: PermissionRowItem) async {
        do {
            let result = try await manager.request(permission: item.permission)
            let displayStatus = PermissionDisplayStatus(result: result)
            statuses[item.id] = displayStatus
            switch displayStatus {
            case .granted:
                bannerMessage = "\(item.title) permission granted."
            case .partial:
                bannerMessage = "\(item.title) granted with partial / limited access."
            case .deniedCanRequest:
                bannerMessage = "\(item.title) permission denied."
            case .deniedPermanently:
                bannerMessage = "\(item.title) denied permanently. Enable it in Settings."
            }
        } catch {
            bannerMessage = "Failed to request \(item.title): \(error.localizedDescription)"
        }
    }

    func requestAll() async {
        guard !isRequestingAll else { return }
        isRequestingAll = true
        defer { isRequestingAll = false }

        let permissions = items.map { $0.permission }
        do {
            let results = try await manager.requestMultiple(permissions: permissions)
            applyStateMap(results)
            let grantedCount = results.values.filter { $0 is CommonPermissionResultGranted || $0 is CommonPermissionResultPartial }.count
            bannerMessage = "\(grantedCount) of \(results.count) permissions granted or partially granted."
        } catch {
            bannerMessage = "Batch request failed: \(error.localizedDescription)"
        }
    }

    func openSettings() {
        manager.openAppSettings()
    }

    private func applyStateMap(_ map: [CommonPermission: CommonPermissionResult]) {
        for item in items {
            if let result = map[item.permission] {
                statuses[item.id] = PermissionDisplayStatus(result: result)
            }
        }
    }
}
