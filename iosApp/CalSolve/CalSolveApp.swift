import SwiftUI

@main
struct CalSolveApp: App {
    @StateObject private var vm = CalSolveViewModel()
    @Environment(\.scenePhase) private var scenePhase

    var body: some Scene {
        WindowGroup {
            MainWorkspaceView(vm: vm)
                .preferredColorScheme(.dark)
        }
        .onChange(of: scenePhase) { _, newPhase in
            if newPhase == .background || newPhase == .inactive {
                vm.onAppBackgrounded()
            }
        }
    }
}
