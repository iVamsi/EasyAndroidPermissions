import SwiftUI

struct DemoScreen: View {
    @StateObject private var viewModel = PermissionDemoViewModel()

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    Text("Native SwiftUI demo backed by EasyAndroidPermissions.framework (:easyandroidpermissions-kmp). States refresh automatically when returning from iOS Settings.")
                        .font(.subheadline)
                        .foregroundStyle(.secondary)

                    statusBanner

                    Button {
                        Task { await viewModel.requestAll() }
                    } label: {
                        HStack(spacing: 8) {
                            if viewModel.isRequestingAll {
                                ProgressView()
                                    .tint(.white)
                            }
                            Text("Request All Permissions")
                                .fontWeight(.semibold)
                        }
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 12)
                    }
                    .buttonStyle(.borderedProminent)
                    .disabled(viewModel.isRequestingAll)

                    Text("Individual Permissions")
                        .font(.headline)
                        .padding(.top, 4)

                    ForEach(viewModel.items) { item in
                        permissionCard(for: item)
                    }

                    Button {
                        viewModel.openSettings()
                    } label: {
                        Label("Open App Settings", systemImage: "gear")
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 10)
                    }
                    .buttonStyle(.bordered)
                    .padding(.top, 4)
                }
                .padding()
            }
            .navigationTitle("EasyPermissions iOS")
        }
    }

    private var statusBanner: some View {
        HStack(spacing: 10) {
            Image(systemName: "info.circle.fill")
                .foregroundStyle(.blue)
            Text(viewModel.bannerMessage)
                .font(.footnote)
                .foregroundStyle(.primary)
            Spacer(minLength: 0)
        }
        .padding(12)
        .background(Color(.secondarySystemBackground))
        .clipShape(RoundedRectangle(cornerRadius: 12))
    }

    private func permissionCard(for item: PermissionRowItem) -> some View {
        let status = viewModel.statuses[item.id] ?? .deniedCanRequest
        return HStack(spacing: 12) {
            Image(systemName: item.systemImage)
                .font(.title3)
                .foregroundStyle(statusColor(status))
                .frame(width: 28)

            VStack(alignment: .leading, spacing: 3) {
                Text(item.title)
                    .font(.body.weight(.semibold))
                Text(item.subtitle)
                    .font(.caption)
                    .foregroundStyle(.secondary)
                Text(status.label)
                    .font(.caption.weight(.medium))
                    .foregroundStyle(statusColor(status))
            }

            Spacer(minLength: 8)

            switch status {
            case .granted:
                Image(systemName: "checkmark.circle.fill")
                    .font(.title2)
                    .foregroundStyle(.green)

            case .partial:
                Button("Settings") {
                    viewModel.openSettings()
                }
                .buttonStyle(.bordered)
                .controlSize(.small)

            case .deniedCanRequest:
                Button("Request") {
                    Task { await viewModel.request(item) }
                }
                .buttonStyle(.borderedProminent)
                .controlSize(.small)

            case .deniedPermanently:
                Button("Settings") {
                    viewModel.openSettings()
                }
                .buttonStyle(.bordered)
                .controlSize(.small)
            }
        }
        .padding(14)
        .background(Color(.secondarySystemBackground))
        .clipShape(RoundedRectangle(cornerRadius: 14))
    }

    private func statusColor(_ status: PermissionDisplayStatus) -> Color {
        switch status {
        case .granted: return .green
        case .partial: return .orange
        case .deniedCanRequest: return .blue
        case .deniedPermanently: return .red
        }
    }
}

#Preview {
    DemoScreen()
}
