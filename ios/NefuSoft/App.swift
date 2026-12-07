import SwiftUI

@main
struct NefuSoftApp: App {
    var body: some Scene { WindowGroup { RootView().preferredColorScheme(.dark) } }
}

struct AnimeRoute: Hashable { let id: String; var ep: String? = nil }
struct MangaRoute: Hashable { let slug: String }
struct ChapterRoute: Hashable { let slug: String; let id: String }
struct DonghuaRoute: Hashable { let url: String }
struct DWatchRoute: Hashable { let url: String }

extension View {
    func withRoutes() -> some View {
        self.navigationDestination(for: AnimeRoute.self) { WatchView(route: $0) }
            .navigationDestination(for: MangaRoute.self) { MangaDetailView(slug: $0.slug) }
            .navigationDestination(for: ChapterRoute.self) { MangaReaderView(slug: $0.slug, chapterId: $0.id) }
            .navigationDestination(for: DonghuaRoute.self) { DonghuaDetailView(url: $0.url) }
            .navigationDestination(for: DWatchRoute.self) { DonghuaWatchView(url: $0.url) }
            .toolbarBackground(Color.nBg, for: .navigationBar)
            .toolbarBackground(.visible, for: .navigationBar)
    }
}

private let TABS: [(String, String)] = [
    ("Home", "house.fill"), ("Donghua", "play.rectangle.fill"), ("Manga", "book.fill"), ("Setting", "gearshape.fill"),
    ("Favorit", "heart.fill"), ("Explore", "magnifyingglass"), ("History", "clock.arrow.circlepath"),
    ("Ongoing", "play.circle.fill"), ("Schedule", "calendar"),
]

struct RootView: View {
    @State private var tab = 0
    var body: some View {
        VStack(spacing: 0) {
            Group {
                switch tab {
                case 0: NavigationStack { HomeView().withRoutes() }
                case 1: NavigationStack { DonghuaHomeView().withRoutes() }
                case 2: NavigationStack { MangaHomeView().withRoutes() }
                case 3: NavigationStack { SettingsView().withRoutes() }
                case 4: NavigationStack { FavoritesView().withRoutes() }
                case 5: NavigationStack { ExploreView().withRoutes() }
                case 6: NavigationStack { HistoryView().withRoutes() }
                case 7: NavigationStack { OngoingView().withRoutes() }
                default: NavigationStack { ScheduleView().withRoutes() }
                }
            }
            HStack(spacing: 0) {
                ForEach(0..<TABS.count, id: \.self) { i in
                    Button { tab = i } label: {
                        VStack(spacing: 2) {
                            Image(systemName: TABS[i].1).font(.system(size: 17))
                            if tab == i { Text(TABS[i].0).font(.system(size: 8, weight: .bold)).lineLimit(1).fixedSize() }
                        }
                        .foregroundColor(tab == i ? .nGold : .white.opacity(0.45)).frame(maxWidth: .infinity)
                    }
                }
            }
            .padding(.top, 8).padding(.bottom, 4).background(Color.nCard)
        }
        .background(Color.nBg.ignoresSafeArea())
    }
}
