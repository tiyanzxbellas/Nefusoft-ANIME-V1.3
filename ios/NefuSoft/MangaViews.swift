import SwiftUI

private let MGENRES = ["Action", "Adventure", "Comedy", "Drama", "Fantasy", "Romance", "Slice-of-life", "Supernatural"]
private let MFORMATS = ["Manga", "Manhwa", "Manhua"]

struct MangaHomeView: View {
    struct Key: Hashable { var q: String; var genre: String; var format: String; var page: Int }
    @State private var q = ""; @State private var genre = ""; @State private var format = ""; @State private var page = 1
    @State private var banners: [MangaItem] = []
    @State private var rows: [(String, [MangaItem])] = []
    @State private var results: [MangaItem] = []
    @State private var loading = false
    @State private var heroIndex = 0
    private let timer = Timer.publish(every: 6, on: .main, in: .common).autoconnect()
    var browsing: Bool { !q.isEmpty || !genre.isEmpty || !format.isEmpty }

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            TextField("Cari manga, manhwa, manhua…", text: $q).textFieldStyle(.roundedBorder).padding(.horizontal, 16)
            ScrollView(.horizontal, showsIndicators: false) { HStack {
                ForEach(MFORMATS, id: \.self) { f in chip(f, format == f) { format = format == f ? "" : f } }
                ForEach(MGENRES, id: \.self) { g in chip(g, genre == g) { genre = genre == g ? "" : g } }
            }.padding(.horizontal, 16) }
            ScrollView {
                if browsing {
                    if loading { ProgressView().tint(.nGold).frame(maxWidth: .infinity, minHeight: 200) }
                    else if results.isEmpty { EmptyState(text: "Tidak ditemukan") }
                    else { LazyVGrid(columns: gridColumns, spacing: 14) { ForEach(results) { m in
                        NavigationLink(value: MangaRoute(slug: m.slug)) { CoverCard(title: m.title, img: m.img, badge: m.type, sub: m.chapter) } } }.padding(.horizontal, 16) }
                } else if rows.isEmpty { ProgressView().tint(.nGold).frame(maxWidth: .infinity, minHeight: 300) }
                else {
                    VStack(alignment: .leading, spacing: 20) {
                        if !banners.isEmpty {
                            TabView(selection: $heroIndex) {
                                ForEach(Array(banners.prefix(5).enumerated()), id: \.offset) { i, m in
                                    NavigationLink(value: MangaRoute(slug: m.slug)) {
                                        ZStack(alignment: .bottomLeading) {
                                            Color.nCard.overlay(RemoteImage(url: m.img)).clipped()
                                            LinearGradient(colors: [.clear, .nBg], startPoint: .top, endPoint: .bottom)
                                            VStack(alignment: .leading, spacing: 6) {
                                                HStack { BadgeView(text: m.type); BadgeView(text: m.status) }
                                                Text(m.title).font(.system(size: 20, weight: .black)).foregroundColor(.white).lineLimit(2).multilineTextAlignment(.leading)
                                                if !m.score.isEmpty { Text("★ \(m.score)").font(.system(size: 12, weight: .bold)).foregroundColor(.nGold) }
                                            }.padding(16).padding(.bottom, 10)
                                        }
                                    }.tag(i)
                                }
                            }.tabViewStyle(.page(indexDisplayMode: .never)).frame(height: 260)
                            .onReceive(timer) { _ in withAnimation { heroIndex = (heroIndex + 1) % max(1, min(5, banners.count)) } }
                        }
                        ForEach(rows.indices, id: \.self) { i in
                            VStack(alignment: .leading) {
                                SectionTitle(title: rows[i].0).padding(.horizontal, 16)
                                ScrollView(.horizontal, showsIndicators: false) { LazyHStack(alignment: .top, spacing: 10) { ForEach(rows[i].1) { m in
                                    NavigationLink(value: MangaRoute(slug: m.slug)) { CoverCard(title: m.title, img: m.img, badge: m.type, sub: m.chapter).frame(width: 108) } } }.padding(.horizontal, 16) }
                            }
                        }
                    }
                }
            }
            if browsing {
                HStack {
                    Button("Sebelumnya") { if page > 1 { page -= 1 } }.disabled(page <= 1)
                    Spacer(); Text("Hal. \(page)").font(.caption); Spacer()
                    Button("Berikutnya") { page += 1 }.disabled(results.count < 10)
                }.padding(.horizontal, 16).tint(.nGold)
            }
        }
        .padding(.top, 8).background(Color.nBg).navigationTitle("Manga").navigationBarTitleDisplayMode(.inline)
        .onChange(of: q) { _ in page = 1 }.onChange(of: genre) { _ in page = 1 }.onChange(of: format) { _ in page = 1 }
        .task {
            if rows.isEmpty {
                async let a = MangaApi.list("/v2/rekomendasi/1"); async let b = MangaApi.list("/v2/rekomendasi/2")
                async let c = MangaApi.list("/v2/terpopuler/1"); async let d = MangaApi.list("/v2/terpopuler/2")
                async let e = MangaApi.list("/v2/latest/1"); async let f = MangaApi.list("/v2/type/Manhwa/1")
                async let g = MangaApi.list("/v2/type/Manhua/1"); async let h = MangaApi.list("/v2/type/Manga/1")
                let (ra, rb, rc, rd, re, rf, rg, rh) = await (a, b, c, d, e, f, g, h)
                banners = ra
                rows = [("Populer", rc), ("Terbaru", re), ("Trending", rd), ("Rekomendasi", rb), ("Manhwa Teratas", rf), ("Manhua Teratas", rg), ("Manga Teratas", rh)].filter { !$0.1.isEmpty }
            }
        }
        .task(id: Key(q: q, genre: genre, format: format, page: page)) {
            guard browsing else { return }
            loading = true
            if !q.isEmpty { try? await Task.sleep(nanoseconds: 400_000_000); if Task.isCancelled { return } }
            let r = q.isEmpty ? await MangaApi.filter(genre: genre, type: format, page: page) : await MangaApi.search(q, page)
            if !Task.isCancelled { results = r; loading = false }
        }
    }
    func chip(_ t: String, _ on: Bool, _ action: @escaping () -> Void) -> some View {
        Button(action: action) { Text(t).font(.system(size: 11, weight: .bold)).padding(.horizontal, 12).padding(.vertical, 6)
            .background(on ? Color.nGold : Color.nCard).foregroundColor(on ? .black : .white).clipShape(Capsule()) }
    }
}

struct MangaDetailView: View {
    let slug: String
    @State private var d: MangaDetail?
    @State private var failed = false
    @State private var search = ""
    @State private var expanded = false
    var body: some View {
        ScrollView {
            if let m = d {
                VStack(alignment: .leading, spacing: 10) {
                    ZStack(alignment: .bottomLeading) {
                        Color.nCard.overlay(RemoteImage(url: m.cover)).frame(height: 260).clipped()
                        LinearGradient(colors: [Color.black.opacity(0.3), .nBg], startPoint: .top, endPoint: .bottom)
                        HStack(alignment: .bottom, spacing: 12) {
                            Color.nCard.frame(width: 100, height: 150).overlay(RemoteImage(url: m.cover)).clipShape(RoundedRectangle(cornerRadius: 10))
                            VStack(alignment: .leading, spacing: 4) {
                                HStack { BadgeView(text: m.type); BadgeView(text: m.status) }
                                Text(m.title).font(.system(size: 18, weight: .black)).foregroundColor(.white).lineLimit(3)
                                if !m.score.isEmpty { Text("★ \(m.score)").font(.system(size: 13, weight: .bold)).foregroundColor(.nGold) }
                            }
                        }.padding(16)
                    }.frame(height: 260)
                    VStack(alignment: .leading, spacing: 8) {
                        if !m.author.isEmpty { Text("Author: \(m.author)").font(.system(size: 11)).foregroundColor(.white.opacity(0.7)) }
                        if !m.released.isEmpty { Text("Rilis: \(m.released)").font(.system(size: 11)).foregroundColor(.white.opacity(0.7)) }
                        if !m.genres.isEmpty { Text(m.genres.joined(separator: " • ")).font(.system(size: 11)).foregroundColor(.nGold) }
                        Text(m.synopsis).font(.system(size: 12)).foregroundColor(.white.opacity(0.7)).lineLimit(expanded ? nil : 4).onTapGesture { expanded.toggle() }
                        if let first = m.chapters.last { NavigationLink(value: ChapterRoute(slug: slug, id: first.id)) { Text("Mulai Baca (Ch. \(first.label))") }.buttonStyle(GoldButtonStyle()) }
                        Text("Daftar Chapter (\(m.chapters.count))").font(.system(size: 16, weight: .black)).foregroundColor(.white).padding(.top, 8)
                        TextField("Cari nomor chapter", text: $search).textFieldStyle(.roundedBorder)
                        ForEach(m.chapters.filter { search.isEmpty || $0.label.contains(search) }, id: \.id) { ch in
                            NavigationLink(value: ChapterRoute(slug: slug, id: ch.id)) {
                                HStack { Text("Chapter \(ch.label)").font(.system(size: 13, weight: .bold)).foregroundColor(.white); Spacer() }
                                    .padding(14).background(Color.nCard).clipShape(RoundedRectangle(cornerRadius: 10))
                            }
                        }
                    }.padding(.horizontal, 16)
                }
            } else if failed {
                VStack(spacing: 8) { Text("Gagal memuat detail").foregroundColor(.white.opacity(0.6)); Button("Coba Lagi") { Task { await load() } }.buttonStyle(GoldButtonStyle()) }.frame(maxWidth: .infinity, minHeight: 300)
            } else { ProgressView().tint(.nGold).frame(maxWidth: .infinity, minHeight: 300) }
        }
        .background(Color.nBg).navigationBarTitleDisplayMode(.inline).task { await load() }
    }
    func load() async { failed = false; d = await MangaApi.detail(slug); failed = d == nil }
}

struct ChapterImage: View {
    let url: String
    @State private var idx = 0
    var sources: [String] { [url, "https://wsrv.nl/?url=\(Net.enc(url))", "https://cf.tiyanstores.workers.dev/?url=\(Net.enc(url))"] }
    var body: some View {
        AsyncImage(url: URL(string: sources[min(idx, sources.count - 1)])) { phase in
            switch phase {
            case .success(let img): img.resizable().scaledToFit()
            case .failure:
                if idx + 1 < sources.count { Color.clear.frame(height: 200).onAppear { idx += 1 } }
                else { Text("Gambar gagal dimuat").font(.caption).foregroundColor(.white.opacity(0.4)).frame(maxWidth: .infinity, minHeight: 120) }
            default: ProgressView().tint(.nGold).frame(maxWidth: .infinity, minHeight: 240)
            }
        }
    }
}

struct MangaReaderView: View {
    let slug: String
    @State var chapterId: String
    @State private var detail: MangaDetail?
    @State private var images: [String]?
    init(slug: String, chapterId: String) { self.slug = slug; _chapterId = State(initialValue: chapterId) }
    var chapters: [MangaChapter] { detail?.chapters ?? [] }
    var pos: Int { chapters.firstIndex { $0.id == chapterId } ?? -1 }
    var navBar: some View {
        HStack {
            Button("‹ Sebelumnya") { if pos >= 0 && pos < chapters.count - 1 { chapterId = chapters[pos + 1].id } }.disabled(!(pos >= 0 && pos < chapters.count - 1))
            Spacer(); Text(pos >= 0 ? "Ch. \(chapters[pos].label)" : "").font(.system(size: 12, weight: .black)).foregroundColor(.nGold); Spacer()
            Button("Berikutnya ›") { if pos > 0 { chapterId = chapters[pos - 1].id } }.disabled(pos <= 0)
        }.padding(12).tint(.nGold)
    }
    var body: some View {
        ScrollView {
            if let imgs = images {
                if imgs.isEmpty {
                    VStack(spacing: 8) { Text("Gambar Gagal Dimuat").bold().foregroundColor(.white)
                        Button("Coba Lagi") { Task { await loadImages() } }.buttonStyle(GoldButtonStyle()) }.frame(maxWidth: .infinity, minHeight: 300)
                } else {
                    LazyVStack(spacing: 0) { navBar; ForEach(imgs.indices, id: \.self) { ChapterImage(url: imgs[$0]) }; navBar }
                }
            } else { ProgressView().tint(.nGold).frame(maxWidth: .infinity, minHeight: 300) }
        }
        .background(Color.black).navigationBarTitleDisplayMode(.inline)
        .task { detail = await MangaApi.detail(slug) }
        .task(id: chapterId) { await loadImages() }
    }
    func loadImages() async { images = nil; images = await MangaApi.images(chapterId) }
}
