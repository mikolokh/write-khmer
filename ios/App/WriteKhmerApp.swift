import SwiftUI

@main
struct WriteKhmerApp: App {
    @StateObject private var model = AppModel()
    @Environment(\.scenePhase) private var phase

    var body: some Scene {
        WindowGroup {
            RootView()
                .environmentObject(model)
                .onChange(of: phase) { p in if p == .active { model.reload() } }
        }
    }
}

struct RootView: View {
    @EnvironmentObject var model: AppModel

    var body: some View {
        TabView {
            NavigationView { SetupView() }
                .navigationViewStyle(.stack)
                .tabItem { Label(model.t("tab_setup"), systemImage: "keyboard") }
            NavigationView { SettingsView() }
                .navigationViewStyle(.stack)
                .tabItem { Label(model.t("tab_settings"), systemImage: "gearshape") }
            NavigationView { ThemesView() }
                .navigationViewStyle(.stack)
                .tabItem { Label(model.t("tab_themes"), systemImage: "paintpalette") }
            NavigationView { TryView() }
                .navigationViewStyle(.stack)
                .tabItem { Label(model.t("tab_test"), systemImage: "character.cursor.ibeam") }
            NavigationView { AboutView() }
                .navigationViewStyle(.stack)
                .tabItem { Label(model.t("tab_about"), systemImage: "heart") }
        }
    }
}
