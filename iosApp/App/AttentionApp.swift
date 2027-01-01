import DeviceActivity
import FamilyControls
import ManagedSettings
import Shared
import SwiftUI

@main
struct AttentionApplication: App {
    @StateObject private var host = Host()
    @Environment(\.scenePhase) var phase

    var body: some Scene {
        WindowGroup {
            ComposeScreen(host: host)
                .ignoresSafeArea()
                .preferredColorScheme(host.colorScheme)
                .tint(Color(uiColor: LakeColors.adaptiveAccent))
                .onAppear {
                    _ = host.privacy
                    host.activate()
                }
                .onChange(of: phase) { if $0 == .active { host.activate() } }
                .onReceive(AuthorizationCenter.shared.$authorizationStatus.receive(on: DispatchQueue.main)) { status in
                    if !Shields.permits(status) { host.panel = nil }
                    host.synchronize()
                }
                .onOpenURL { url in
                    if url.absoluteString == "attention://focus" { host.adapter.startFocus() }
                }
                .sheet(item: $host.panel) { panel in
                    NativePanel(host: host, panel: panel)
                }
                .alert("Attention", isPresented: Binding(get: { host.message != nil },
                                                        set: { if !$0 { host.message = nil } })) {
                    Button("OK", role: .cancel) {}
                } message: { Text(host.message ?? "") }
        }
    }
}

private struct ComposeScreen: UIViewControllerRepresentable {
    let host: Host
    func makeUIViewController(context: Context) -> UIViewController { host.adapter.controller() }
    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}

private struct NativePanel: View {
    @ObservedObject var host: Host
    let panel: Panel
    @State private var selection = FamilyActivitySelection()
    @State private var failed = false
    @State private var candidate: Selections.Entry?
    var state: Snapshot { host.state }

    var body: some View {
        NavigationStack {
            SwiftUI.Group {
                switch panel {
                case .selection(let key):
                    FamilyActivityPicker(selection: $selection)
                        .onAppear { selection.applicationTokens = host.selections.tokens(key) }
                        .navigationTitle(state.text("Chọn từng ứng dụng", "Choose individual apps"))
                        .toolbar {
                            Button(state.text("Lưu", "Save")) { host.saveSelection(selection, key: key) }
                        }
                case .pass: passList
                case .report(let weekly):
                    DeviceActivityReport(.init("usage-" + state.language), filter: filter(weekly))
                        .navigationTitle(weekly ? state.text("7 ngày", "Last 7 days") : state.text("Hôm nay", "Today"))
                case .viewer(let site, let script):
                    if failed {
                        Button(state.text("Thử lại", "Try again")) { failed = false }
                    } else {
                        FilteredViewer(site: site, script: script) { failed = true }
                            .navigationTitle(site.domain)
                    }
                }
            }
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(state.text("Đóng", "Close")) { host.panel = nil }
                }
            }
        }
    }

    private var passList: some View {
        let now = Date()
        let entries = host.selections.entries.filter {
            state.shouldShield($0.id, in: $0.groups, at: now, authorized: Shields.authorized)
        }
        return List {
            if entries.isEmpty { Text(state.text("Không có ứng dụng bị chặn.", "No shielded apps.")) }
            ForEach(entries) { entry in
                Button { candidate = entry } label: { Label(entry.token) }
            }
        }
        .navigationTitle(state.text("Chọn một ứng dụng", "Choose one app"))
        .alert(state.text("Mở khóa 15 phút?", "Allow for 15 minutes?"),
               isPresented: Binding(get: { candidate != nil }, set: { if !$0 { candidate = nil } }),
               presenting: candidate) { entry in
            Button(state.text("Cho phép", "Allow")) {
                if Shields.authorized { host.adapter.grantPass(identifier: entry.id) }
                host.panel = nil
            }
            Button(state.text("Hủy", "Cancel"), role: .cancel) {}
        }
    }

    private func filter(_ weekly: Bool) -> DeviceActivityFilter {
        let calendar = Calendar.current
        let today = calendar.startOfDay(for: Date())
        let from = calendar.date(byAdding: .day, value: weekly ? -6 : 0, to: today)!
        let until = calendar.date(byAdding: .day, value: 1, to: today)!
        return DeviceActivityFilter(segment: .daily(during: DateInterval(start: from, end: until)),
                                    users: .all, devices: .init([.iPhone]),
                                    applications: host.selections.tokens("BUDGET"))
    }
}
