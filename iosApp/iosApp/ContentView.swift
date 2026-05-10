import SwiftUI
import shared

struct ContentView: View {

    let appModule: AppModule

    /// When created by `RootView`, the router is injected via the
    /// environment. The `@EnvironmentObject` property wrapper picks it up
    /// from the parent.
    @EnvironmentObject private var router: NavigationRouter

    var body: some View {
        TabView(selection: $router.selectedTab) {
            NavigationStack(path: $router.servers) {
                ServerListView()
            }
            .tabItem {
                Label("Servers", systemImage: "list.bullet")
            }
            .tag(AppTab.servers)

            NavigationStack(path: $router.items) {
                ItemListView()
            }
            .tabItem {
                Label("Items", systemImage: "shippingbox")
            }
            .tag(AppTab.items)

            NavigationStack(path: $router.monuments) {
                MonumentListView()
            }
            .tabItem {
                Label("Monuments", systemImage: "building.columns")
            }
            .tag(AppTab.monuments)

            NavigationStack(path: $router.raids) {
                RaidSchedulerView()
            }
            .tabItem {
                Label("Raids", systemImage: "calendar.badge.clock")
            }
            .tag(AppTab.raids)

            NavigationStack(path: $router.settings) {
                SettingsView()
            }
            .tabItem {
                Label("Settings", systemImage: "gear")
            }
            .tag(AppTab.settings)
        }
    }
}

struct ContentView_Previews: PreviewProvider {
    static var previews: some View {
        ContentView(appModule: AppModuleImpl())
            .environmentObject(NavigationRouter())
    }
}