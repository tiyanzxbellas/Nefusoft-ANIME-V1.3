import SwiftUI
import AVKit
import WebKit

struct DonghuaHomeView: View {
    struct Key: Hashable { var q: String; var genre: String; var category: String; var page: Int }
    @State private var q = ""; @State private var genre = ""; @State private var category = ""; @State private var page = 1
    @State private var genres: [(String, String)] = []
    @State private var ongoing: [DCard] = []; @State private var completed: [DCard] = []
    @State private var homeLoaded = false; @State private var homeError = false
    @State private var results: [DCard] = []; @State private var loading = false
    @State private var heroIndex = 0
    @State private var retry = 0
    private let timer = Timer.publish(every: 6, on: .main, in: .common).autoconnect()
    var browsing: Bool { !q.isEmpty || !genre.isEmpty || !category.isEmpty }

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            TextField("Cari donghua…", text: $q).textFieldStyle(.roundedBorder).padding(.horizontal, 16)
            ScrollView(.horizontal, showsIndicators: false) { HStack {
                chip("Ongoing", category == "ongoing") { category = category == "ongoing" ? "" : "ongoing" }
                chip("Completed", category == "completed") { category = category == "completed" ? "" : "completed" }
                ForEach(genres, id: \.1) { g in chip(g.0, genre == g.1) { genre = genre == g.1 ? "" : g.1 } }
            }.padding(.horizontal, 16) }
            ScrollView {
                if browsing {
                    if loading { ProgressView().tint(.nGold).frame(maxWidth: .infinity, minHeight: 200) }
                    else if results.isEmpty { EmptyState(text: "Tidak ditemukan") }
                    else { LazyVGrid(columns: gridColumns, spacing: 14) { ForEach(results) { c in
                        NavigationLink(value: DonghuaRoute(url: c.url)) { CoverCard(title: c.title, img: c.poster, badge: c.sub, sub: c.status) } } }.padding(.horizontal, 16) }
                } else if homeError {
                    VStack(spacing: 8) { Text("Gagal Memuat Donghua").bold().foregroundColor(.white)
                        Text("Sumber Donghua tidak dapat dimuat").font(.caption).foregroundColor(.white.opacity(0.5))
                        Button("Coba Lagi") { homeError = false; retry += 1 }.buttonStyle(GoldButtonStyle()) }.frame(maxWidth: .infinity, minHeight: 300)
                } else if !homeLoaded { ProgressView().tint(.nGold).frame(maxWidth: .infinity, minHeight: 300) }
                else {
                    VStack(alignment: .leading, spacing: 20) {
                        let hero = Array(ongoing.prefix(5))
                        if !hero.isEmpty {
                            TabView(selection: $heroIndex) {
                                ForEach(Array(hero.enumerated()), id: \.offset) { i, c in
                                    NavigationLink(value: DonghuaRoute(url: c.url)) {
                                        ZStack(alignment: .bottomLeading) {
                                            Color.nCard.overlay(RemoteImage(url: c.poster)).clipped()
                                            LinearGradient(colors: [Color.black.opacity(0.2), .nBg], startPoint: .top, endPoint: .bottom)
                                            VStack(alignment: .leading, spacing: 6) {
                                                BadgeView(text: c.status.isEmpty ? "Ongoing" : c.status)
                                                Text(c.title).font(.system(size: 20, weight: .black)).foregroundColor(.white).lineLimit(2).multilineTextAlignment(.leading)
                                            }.padding(16).padding(.bottom, 10)
                                        }
                                    }.tag(i)
                                }
                            }.tabViewStyle(.page(indexDisplayMode: .never)).frame(height: 260)
                            .onReceive(timer) { _ in withAnimation { heroIndex = (heroIndex + 1) % hero.count } }
                        }
                        section("Sedang Tayang", ongoing); section("Sudah Tamat", completed)
                    }
                }
            }
            if browsing {
                HStack {
                    Button("Sebelumnya") { if page > 1 { page -= 1 } }.disabled(page <= 1)
                    Spacer(); Text("Hal. \(page)").font(.caption); Spacer()
                    Button("Berikutnya") { page += 1 }.disabled(results.isEmpty)
                }.padding(.horizontal, 16).tint(.nGold)
            }
        }
        .padding(.top, 8).background(Color.nBg).navigationTitle("Donghua").navigationBarTitleDisplayMode(.inline)
        .onChange(of: q) { _ in page = 1 }.onChange(of: genre) { _ in page = 1 }.onChange(of: category) { _ in page = 1 }
        .task(id: retry) {
            if !homeLoaded {
                async let o = DonghuaApi.archive("/ongoing/"); async let c = DonghuaApi.archive("/completed/")
                let (ro, rc) = await (o, c)
                if ro.isEmpty && rc.isEmpty { homeError = true } else { ongoing = ro; completed = rc; homeLoaded = true }
            }
            if genres.isEmpty { genres = await DonghuaApi.genres() }
        }
        .task(id: Key(q: q, genre: genre, category: category, page: page)) {
            guard browsing else { return }
            loading = true
            if !q.isEmpty { try? await Task.sleep(nanoseconds: 500_000_000); if Task.isCancelled { return } }
            let r = await DonghuaApi.archive(DonghuaApi.browsePath(page: page, query: q, genre: genre, category: category))
            if !Task.isCancelled { results = r; loading = false }
        }
    }
    func section(_ title: String, _ list: [DCard]) -> some View {
        Group { if !list.isEmpty {
            VStack(alignment: .leading) {
                SectionTitle(title: title).padding(.horizontal, 16)
                ScrollView(.horizontal, showsIndicators: false) { LazyHStack(alignment: .top, spacing: 10) { ForEach(list) { c in
                    NavigationLink(value: DonghuaRoute(url: c.url)) { CoverCard(title: c.title, img: c.poster, badge: c.sub, sub: c.status).frame(width: 108) } } }.padding(.horizontal, 16) }
            }
        } }
    }
    func chip(_ t: String, _ on: Bool, _ action: @escaping () -> Void) -> some View {
        Button(action: action) { Text(t).font(.system(size: 11, weight: .bold)).padding(.horizontal, 12).padding(.vertical, 6)
            .background(on ? Color.nGold : Color.nCard).foregroundColor(on ? .black : .white).clipShape(Capsule()) }
    }
}

struct DonghuaDetailView: View {
    let url: String
    @State private var d: DDetail?
    @State private var failed = false
    @State private var search = ""
    var body: some View {
        ScrollView {
            if let m = d {
                VStack(alignment: .leading, spacing: 10) {
                    ZStack(alignment: .bottomLeading) {
                        Color.nCard.overlay(RemoteImage(url: m.poster)).frame(height: 260).clipped()
                        LinearGradient(colors: [Color.black.opacity(0.3), .nBg], startPoint: .top, endPoint: .bottom)
                        HStack(alignment: .bottom, spacing: 12) {
                            Color.nCard.frame(width: 100, height: 150).overlay(RemoteImage(url: m.poster)).clipShape(RoundedRectangle(cornerRadius: 10))
                            VStack(alignment: .leading, spacing: 4) {
                                BadgeView(text: m.info.first { $0.0 == "status" }?.1 ?? "")
                                Text(m.title).font(.system(size: 18, weight: .black)).foregroundColor(.white).lineLimit(3)
                                if !m.alt.isEmpty { Text(m.alt).font(.system(size: 10)).foregroundColor(.white.opacity(0.5)).lineLimit(2) }
                            }
                        }.padding(16)
                    }.frame(height: 260)
                    VStack(alignment: .leading, spacing: 8) {
                        ForEach(Array(m.info.filter { !$0.1.isEmpty }.prefix(8).enumerated()), id: \.offset) { _, kv in
                            Text("\(kv.0.prefix(1).uppercased() + kv.0.dropFirst()): \(kv.1)").font(.system(size: 11)).foregroundColor(.white.opacity(0.7)) }
                        if !m.genres.isEmpty { Text(m.genres.joined(separator: " • ")).font(.system(size: 11)).foregroundColor(.nGold) }
                        Text(m.synopsis).font(.system(size: 12)).foregroundColor(.white.opacity(0.7)).lineLimit(6)
                        if let first = m.episodes.last { NavigationLink(value: DWatchRoute(url: first.url)) { Text("Mulai Nonton (\(first.label))") }.buttonStyle(GoldButtonStyle()) }
                        Text("Daftar Episode (\(m.episodes.count))").font(.system(size: 16, weight: .black)).foregroundColor(.white).padding(.top, 8)
                        TextField("Cari episode", text: $search).textFieldStyle(.roundedBorder)
                        ForEach(m.episodes.filter { search.isEmpty || $0.label.localizedCaseInsensitiveContains(search) }, id: \.url) { ep in
                            NavigationLink(value: DWatchRoute(url: ep.url)) {
                                HStack { VStack(alignment: .leading) {
                                    Text(ep.label).font(.system(size: 13, weight: .bold)).foregroundColor(.white)
                                    if !ep.title.isEmpty { Text(ep.title).font(.system(size: 10)).foregroundColor(.white.opacity(0.5)).lineLimit(1) } }
                                    Spacer(); Text(ep.date).font(.system(size: 10)).foregroundColor(.nGold) }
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
    func load() async { failed = false; d = await DonghuaApi.detail(url); failed = d == nil }
}

struct EmbedWebView: UIViewRepresentable {
    let src: String
    func makeUIView(context: Context) -> WKWebView {
        let cfg = WKWebViewConfiguration(); cfg.allowsInlineMediaPlayback = true; cfg.mediaTypesRequiringUserActionForPlayback = []
        let w = WKWebView(frame: .zero, configuration: cfg)
        w.isOpaque = false; w.backgroundColor = .black; w.scrollView.backgroundColor = .black
        w.navigationDelegate = context.coordinator; context.coordinator.host = URL(string: src)?.host ?? ""
        if let u = URL(string: src) { var r = URLRequest(url: u); r.setValue(DonghuaApi.base + "/", forHTTPHeaderField: "Referer"); w.load(r) }
        return w
    }
    func updateUIView(_ uiView: WKWebView, context: Context) {}
    func makeCoordinator() -> Coordinator { Coordinator() }
    final class Coordinator: NSObject, WKNavigationDelegate {
        var host = ""
        // blokir pengalihan halaman utama ke situs lain (iklan/popup)
        func webView(_ webView: WKWebView, decidePolicyFor action: WKNavigationAction, decisionHandler: @escaping (WKNavigationActionPolicy) -> Void) {
            if action.targetFrame?.isMainFrame == true, action.navigationType != .other, let h = action.request.url?.host, h != host { decisionHandler(.cancel); return }
            decisionHandler(.allow)
        }
    }
}

struct DonghuaWatchView: View {
    @State var url: String
    @State private var data: (DWatch, [DEpisode])?
    @State private var failed = false
    @State private var server: DServer?
    init(url: String) { _url = State(initialValue: url) }
    var body: some View {
        VStack(spacing: 0) {
            ZStack {
                Color.black
                if let s = server, !s.url.isEmpty {
                    let u = s.url.components(separatedBy: "?")[0].lowercased()
                    if u.hasSuffix(".mp4") || u.hasSuffix(".m3u8"), let link = URL(string: s.url) { VideoPlayer(player: AVPlayer(url: link)).id(s.url) }
                    else { EmbedWebView(src: s.url).id(s.url) }
                } else { Text(data == nil ? "Memuat…" : "Server tidak tersedia").font(.caption).foregroundColor(.white.opacity(0.6)) }
            }.aspectRatio(16/9, contentMode: .fit)
            if let (w, eps) = data {
                let pos = eps.firstIndex { $0.url.trimmingCharacters(in: CharacterSet(charactersIn: "/")) == url.trimmingCharacters(in: CharacterSet(charactersIn: "/")) } ?? -1
                ScrollView {
                    VStack(alignment: .leading, spacing: 12) {
                        Text(w.title).font(.system(size: 16, weight: .black)).foregroundColor(.white)
                        if w.servers.count > 1 {
                            ScrollView(.horizontal, showsIndicators: false) { HStack { ForEach(w.servers, id: \.self) { s in
                                Button { server = s } label: { Text(s.name).font(.system(size: 11, weight: .bold)).padding(.horizontal, 12).padding(.vertical, 6)
                                    .background(server == s ? Color.nGold : Color.nCard).foregroundColor(server == s ? .black : .white).clipShape(Capsule()) } } } }
                        }
                        HStack {
                            Button("‹ Sebelumnya") { if pos >= 0 && pos < eps.count - 1 { url = eps[pos + 1].url } }.disabled(!(pos >= 0 && pos < eps.count - 1))
                            Spacer()
                            if let s = server, let u = URL(string: s.url) { Link("Buka di browser", destination: u) }
                            Spacer()
                            Button("Berikutnya ›") { if pos > 0 { url = eps[pos - 1].url } }.disabled(pos <= 0)
                        }.font(.system(size: 12, weight: .bold)).tint(.nGold)
                        if !w.downloads.isEmpty {
                            Text("Download").font(.system(size: 14, weight: .black)).foregroundColor(.white)
                            ForEach(w.downloads.indices, id: \.self) { i in
                                Text(w.downloads[i].0).font(.system(size: 11, weight: .bold)).foregroundColor(.nGold)
                                ScrollView(.horizontal, showsIndicators: false) { HStack { ForEach(w.downloads[i].1.indices, id: \.self) { j in
                                    if let u = URL(string: w.downloads[i].1[j].1) { Link(w.downloads[i].1[j].0, destination: u).font(.system(size: 11)).padding(8).overlay(RoundedRectangle(cornerRadius: 6).stroke(Color.nGold)).foregroundColor(.nGold) } } } }
                            }
                        }
                        if !eps.isEmpty {
                            Text("Episode lain").font(.system(size: 14, weight: .black)).foregroundColor(.white)
                            ForEach(eps, id: \.url) { ep in
                                let on = ep.url.trimmingCharacters(in: CharacterSet(charactersIn: "/")) == url.trimmingCharacters(in: CharacterSet(charactersIn: "/"))
                                Button { url = ep.url } label: { HStack { Text(ep.label).font(.system(size: 12, weight: .bold)).foregroundColor(on ? .nGold : .white); Spacer() }
                                    .padding(12).background(on ? Color.nGold.opacity(0.2) : Color.nCard).clipShape(RoundedRectangle(cornerRadius: 10)) }
                            }
                        }
                    }.padding(16)
                }
            } else if failed {
                VStack(spacing: 8) { Text("Gagal memuat episode").foregroundColor(.white.opacity(0.6)); Button("Coba Lagi") { Task { await load() } }.buttonStyle(GoldButtonStyle()) }.frame(maxHeight: .infinity)
            } else { ProgressView().tint(.nGold).frame(maxHeight: .infinity) }
        }
        .background(Color.nBg).navigationBarTitleDisplayMode(.inline)
        .task(id: url) { await load() }
    }
    func load() async {
        data = nil; failed = false; server = nil
        data = await DonghuaApi.watch(url); failed = data == nil
        server = data?.0.servers.first
    }
}
