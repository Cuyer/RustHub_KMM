import SwiftUI
import shared

struct ContentView: View {

    let appModule: AppModule

    @StateObject private var router = NavigationRouter()

    var body: some View {
        ZStack {
            LinearGradient(
                colors: [
                    Color.colorBackground,
                    Color.colorBackground.opacity(0.85)
                ],
                startPoint: .top,
                endPoint: .bottom
            )
            .ignoresSafeArea()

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

                NavigationStack(path: $router.settings) {
                    SettingsView()
                }
                .tabItem {
                    Label("Settings", systemImage: "gear")
                }
                .tag(AppTab.settings)
            }
            .environmentObject(router)
        }
        .snackbarHost()
    }
}

struct ContentView_Previews: PreviewProvider {
    static var previews: some View {
        ContentView(appModule: AppModuleImpl())
    }
}