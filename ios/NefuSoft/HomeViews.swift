import SwiftUI

struct HomeView: View {
    @State private var schedule: [String: [Anime]] = [:]
    @State private var ongoing: [Anime] = []
    @State private var popular: [Anime] = []
    @State private var loading = true
    @State private var heroIndex = 0
    private let timer = Timer.publish(every: 6, on: .main, in: .common).autoconnect()

    var today: [Anime] { (schedule[todayKey()] ?? []).filter { $0.status == "ONGOING" } }
    var hero: [Anime] { today.isEmpty ? Array(ongoing.prefix(5)) : today }

    var body: some View {
        ScrollView {
            if loading { ProgressView().tint(.nGold).frame(maxWidth: .infinity, minHeight: 300) }
            else {
                VStack(alignment: .leading, spacing: 20) {
                    if !hero.isEmpty {
                        TabView(selection: $heroIndex) {
                            ForEach(Array(hero.enumerated()), id: \.offset) { idx, a in
                                NavigationLink(value: AnimeRoute(id: a.id)) {
                                    ZStack(alignment: .bottomLeading) {
                                        Color.nCard.overlay(RemoteImage(url: a.cover)).clipped()
                                        LinearGradient(colors: [.clear, Color.nBg.opacity(0.6), .nBg], startPoint: .top, endPoint: .bottom)
                                        VStack(alignment: .leading, spacing: 8) {
                                            HStack { BadgeView(text: "Today"); BadgeView(text: a.type) }
                                            Text(a.title).font(.system(size: 22, weight: .black)).foregroundColor(.white).lineLimit(2).multilineTextAlignment(.leading)
                                            if !a.genre.isEmpty { Text(a.genre.replacingOccurrences(of: ",", with: " • ")).font(.system(size: 11)).foregroundColor(.white.opacity(0.6)).lineLimit(1) }
                                            Text("▶ TONTON").font(.system(size: 12, weight: .black)).foregroundColor(.black).padding(.horizontal, 20).padding(.vertical, 8).background(Color.nGold).cornerRadius(6)
                                        }.padding(16).padding(.bottom, 12)
                                    }
                                }.tag(idx)
                            }
                        }
                        .tabViewStyle(.page(indexDisplayMode: .never)).frame(height: 300)
                        .onReceive(timer) { _ in if !hero.isEmpty { withAnimation { heroIndex = (heroIndex + 1) % hero.count } } }
                    }
                    row("Anime yang sedang tayang", "Ongoing", ongoing)
                    if !today.isEmpty { row("Anime hari ini", "Today", today) }
                    SectionTitle(title: "Anime populer sepanjang waktu").padding(.horizontal, 16)
                    ForEach(Array(popular.prefix(10).enumerated()), id: \.offset) { i, a in
                        NavigationLink(value: AnimeRoute(id: a.id)) {
                            HStack(spacing: 12) {
                                Text("\(i + 1)").font(.system(size: 32, weight: .black)).foregroundColor(i < 3 ? .nGold : .white.opacity(0.3)).frame(width: 48)
                                Color.nCard.frame(width: 48, height: 72).overlay(RemoteImage(url: a.poster)).clipShape(RoundedRectangle(cornerRadius: 8))
                                VStack(alignment: .leading, spacing: 4) {
                                    Text(a.title).font(.system(size: 13, weight: .bold)).foregroundColor(.white).lineLimit(2).multilineTextAlignment(.leading)
                                    Text([a.type, a.status].filter { !$0.isEmpty }.joined(separator: " • ")).font(.system(size: 10)).foregroundColor(.white.opacity(0.5))
                                }
                                Spacer()
                            }
                            .padding(.horizontal, 16).frame(height: 96)
                            .background(i < 3 ? AnyShapeStyle(LinearGradient(colors: [Color.nGold.opacity(0.2), .nCard], startPoint: .leading, endPoint: .trailing)) : AnyShapeStyle(Color.nCard))
                            .clipShape(RoundedRectangle(cornerRadius: 16)).padding(.horizontal, 16)
                        }
                    }
                }.padding(.bottom, 16)
            }
        }
        .background(Color.nBg).navigationTitle("NefuSoft").navigationBarTitleDisplayMode(.inline)
        .task {
            if loading {
                async let s = Api.schedule(); async let o = Api.ongoing(); async let p = Api.popular()
                schedule = await s; ongoing = await o.shuffled(); popular = await p; loading = false
            }
        }
    }

    func row(_ title: String, _ tag: String, _ list: [Anime]) -> some View {
        VStack(alignment: .leading) {
            HStack { SectionTitle(title: title); BadgeView(text: tag) }.padding(.horizontal, 16)
            ScrollView(.horizontal, showsIndicators: false) {
                LazyHStack(alignment: .top, spacing: 10) {
                    ForEach(list) { a in
                        NavigationLink(value: AnimeRoute(id: a.id)) { CoverCard(title: a.title, img: a.poster, badge: a.type.isEmpty ? a.status : a.type, sub: "").frame(width: 108) }
                    }
                }.padding(.horizontal, 16)
            }
        }
    }
}

struct ExploreView: View {
    struct Key: Hashable { var q: String; var genres: [String]; var page: Int }
    @State private var q = ""
    @State private var genres: [(String, String)] = []
    @State private var selected: [String] = []
    @State private var page = 1
    @State private var results: [Anime] = []
    @State private var loading = true
    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            TextField("Cari anime…", text: $q).textFieldStyle(.roundedBorder).padding(.horizontal, 16)
            if q.isEmpty && !genres.isEmpty {
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack { ForEach(genres, id: \.0) { g in
                        Button { if selected.contains(g.0) { selected.removeAll { $0 == g.0 } } else { selected.append(g.0) } } label: {
                            Text(g.1).font(.system(size: 11, weight: .bold)).padding(.horizontal, 12).padding(.vertical, 6)
                                .background(selected.contains(g.0) ? Color.nGold : Color.nCard).foregroundColor(selected.contains(g.0) ? .black : .white).clipShape(Capsule())
                        }
                    } }.padding(.horizontal, 16)
                }
            }
            ScrollView {
                if loading { ProgressView().tint(.nGold).frame(maxWidth: .infinity, minHeight: 200) }
                else if results.isEmpty { EmptyState(text: "Tidak ditemukan") }
                else { LazyVGrid(columns: gridColumns, spacing: 14) { ForEach(results) { a in
                    NavigationLink(value: AnimeRoute(id: a.id)) { CoverCard(title: a.title, img: a.poster, badge: a.type.isEmpty ? a.status : a.type, sub: "") } } }.padding(.horizontal, 16) }
            }
            HStack {
                Button("Sebelumnya") { if page > 1 { page -= 1 } }.disabled(page <= 1)
                Spacer(); Text("Hal. \(page)").font(.caption); Spacer()
                Button("Berikutnya") { page += 1 }.disabled(results.isEmpty)
            }.padding(.horizontal, 16).padding(.bottom, 6).tint(.nGold)
        }
        .padding(.top, 8).background(Color.nBg).navigationTitle("Explore").navigationBarTitleDisplayMode(.inline)
        .onChange(of: q) { _ in page = 1 }
        .onChange(of: selected) { _ in page = 1 }
        .task { genres = await Api.genres() }
        .task(id: Key(q: q, genres: selected, page: page)) {
            loading = true
            if !q.isEmpty { try? await Task.sleep(nanoseconds: 400_000_000); if Task.isCancelled { return } }
            let r: [Anime]
            if !q.isEmpty { r = await Api.search(q, page) } else if !selected.isEmpty { r = await Api.byGenres(selected, page) } else { r = await Api.popular(page) }
            if !Task.isCancelled { results = r; loading = false }
        }
    }
}

struct OngoingView: View {
    @State private var page = 0
    @State private var list: [Anime] = []
    @State private var loading = true
    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 10) {
                SectionTitle(title: "Ongoing Anime", subtitle: "Anime yang sedang tayang saat ini").padding(.horizontal, 16)
                LazyVGrid(columns: gridColumns, spacing: 14) { ForEach(list) { a in
                    NavigationLink(value: AnimeRoute(id: a.id)) { CoverCard(title: a.title, img: a.poster, badge: a.type.isEmpty ? a.status : a.type, sub: "") } } }.padding(.horizontal, 16)
                if loading { ProgressView().tint(.nGold).frame(maxWidth: .infinity) }
                else { Button("Muat lagi") { page += 1 }.buttonStyle(GoldButtonStyle()).frame(maxWidth: .infinity) }
            }.padding(.vertical, 8)
        }
        .background(Color.nBg).navigationTitle("Ongoing").navigationBarTitleDisplayMode(.inline)
        .task(id: page) {
            loading = true
            let more = await Api.ongoing(page)
            for a in more where !list.contains(where: { $0.id == a.id }) { list.append(a) }
            loading = false
        }
    }
}

struct ScheduleView: View {
    @State private var schedule: [String: [Anime]]? = nil
    @State private var day = todayKey()
    private var order: [String] { Array(DAYS.dropFirst()) + [DAYS[0]] }
    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            SectionTitle(title: "JADWAL TAYANG", subtitle: "Rilis anime tiap hari").padding(.horizontal, 16)
            ScrollView(.horizontal, showsIndicators: false) {
                HStack { ForEach(order, id: \.self) { d in
                    Button { day = d } label: { Text(d).font(.system(size: 11, weight: .black)).padding(.horizontal, 14).padding(.vertical, 7)
                        .background(day == d ? Color.nGold : Color.nCard).foregroundColor(day == d ? .black : .white).clipShape(Capsule()) } } }.padding(.horizontal, 16)
            }
            ScrollView {
                if schedule == nil { ProgressView().tint(.nGold).frame(maxWidth: .infinity, minHeight: 200) }
                else if (schedule?[day] ?? []).isEmpty { EmptyState(text: "Belum ada jadwal") }
                else { LazyVStack(spacing: 10) { ForEach(schedule?[day] ?? []) { a in
                    NavigationLink(value: AnimeRoute(id: a.id)) {
                        HStack(alignment: .top, spacing: 12) {
                            Color.nCard.frame(width: 72, height: 108).overlay(RemoteImage(url: a.poster)).clipShape(RoundedRectangle(cornerRadius: 8))
                            VStack(alignment: .leading, spacing: 4) {
                                Text(a.title).font(.system(size: 14, weight: .bold)).foregroundColor(.white).lineLimit(2).multilineTextAlignment(.leading)
                                Text("Time  \(a.time.isEmpty ? "-" : a.time)").font(.system(size: 11, weight: .bold)).foregroundColor(.nGold)
                                Text("Genre  \(a.genre.isEmpty ? "-" : a.genre.replacingOccurrences(of: ",", with: ", "))").font(.system(size: 11)).foregroundColor(.white.opacity(0.7))
                                BadgeView(text: a.status)
                            }
                            Spacer()
                        }.padding(10).background(Color.nCard).clipShape(RoundedRectangle(cornerRadius: 14))
                    } } }.padding(.horizontal, 16) }
            }
        }
        .padding(.top, 8).background(Color.nBg).navigationTitle("Schedule").navigationBarTitleDisplayMode(.inline)
        .task { schedule = await Api.schedule() }
    }
}

struct FavoritesView: View {
    @State private var items: [J] = Store.favorites()
    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 10) {
                SectionTitle(title: "Daftar Favorit", subtitle: "Koleksi anime favorit pilihan kamu").padding(.horizontal, 16)
                if items.isEmpty { EmptyState(text: "Belum ada anime favorit") }
                else { LazyVGrid(columns: gridColumns, spacing: 14) { ForEach(items.indices, id: \.self) { i in
                    let f = items[i]
                    ZStack(alignment: .topTrailing) {
                        NavigationLink(value: AnimeRoute(id: f.str("anime_id"))) { CoverCard(title: f.str("anime_title"), img: f.str("anime_image"), badge: f.str("type"), sub: "") }
                        Button { Store.removeFavorite(f.str("anime_id")); items = Store.favorites() } label: {
                            Image(systemName: "trash.fill").font(.system(size: 13)).foregroundColor(.nGold).padding(7).background(Color.black.opacity(0.6)).clipShape(Circle()) }.padding(4)
                    } } }.padding(.horizontal, 16) }
            }.padding(.vertical, 8)
        }
        .background(Color.nBg).navigationTitle("Favorit").navigationBarTitleDisplayMode(.inline).onAppear { items = Store.favorites() }
    }
}

struct HistoryView: View {
    @State private var items: [J] = []
    private func load() { var seen = Set<String>(); items = Store.history().filter { seen.insert($0.str("anime_id")).inserted } }
    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 10) {
                SectionTitle(title: "Riwayat Nonton", subtitle: "Lanjutkan anime yang sedang kamu tonton").padding(.horizontal, 16)
                if items.isEmpty { EmptyState(text: "Belum ada riwayat tontonan") }
                else { LazyVStack(spacing: 10) { ForEach(items.indices, id: \.self) { i in
                    let h = items[i]; let dur = h.dbl("duration"); let cur = h.dbl("current_time")
                    HStack(spacing: 12) {
                        NavigationLink(value: AnimeRoute(id: h.str("anime_id"), ep: h.str("episode_id"))) {
                            HStack(spacing: 12) {
                                Color.nCard.frame(width: 64, height: 96).overlay(RemoteImage(url: h.str("anime_image"))).clipShape(RoundedRectangle(cornerRadius: 8))
                                VStack(alignment: .leading, spacing: 5) {
                                    Text(h.str("anime_title")).font(.system(size: 13, weight: .bold)).foregroundColor(.white).lineLimit(2).multilineTextAlignment(.leading)
                                    Text("Episode \(h.str("episode_index"))").font(.system(size: 11, weight: .bold)).foregroundColor(.nGold)
                                    if dur > 0 { ProgressView(value: min(max(cur / dur, 0), 1)).tint(.nGold) }
                                }
                                Spacer()
                            }
                        }
                        Button { Store.removeAnimeHistory(h.str("anime_id")); load() } label: { Image(systemName: "trash").foregroundColor(.white.opacity(0.6)) }
                    }.padding(10).background(Color.nCard).clipShape(RoundedRectangle(cornerRadius: 14))
                } }.padding(.horizontal, 16) }
            }.padding(.vertical, 8)
        }
        .background(Color.nBg).navigationTitle("History").navigationBarTitleDisplayMode(.inline).onAppear { load() }
    }
}
