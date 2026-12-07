import SwiftUI
import AVKit

struct WatchView: View {
    let route: AnimeRoute
    @State private var detail: Detail?
    @State private var epId: String?
    @State private var servers: [Server] = []
    @State private var selected: Server?
    @State private var player: AVPlayer?
    @State private var observer: Any?
    @State private var fav = false
    @State private var recs: [Anime] = []
    @State private var expanded = false
    @State private var speed: Float = 1
    @Environment(\.dismiss) private var dismiss

    var currentEp: Episode? { detail?.episodes.first { $0.id == epId } }

    var body: some View {
        VStack(spacing: 0) {
            ZStack {
                Color.black
                if let s = selected {
                    if s.isDirect, let p = player { VideoPlayer(player: p) }
                    else if !s.isDirect {
                        VStack(spacing: 8) {
                            Text("Server ini berupa embed. Pilih server lain atau buka di browser.").font(.caption).foregroundColor(.white.opacity(0.7)).multilineTextAlignment(.center)
                            if let u = URL(string: s.link) { Link("Buka di browser", destination: u).font(.system(size: 12, weight: .bold)).foregroundColor(.nGold) }
                        }.padding()
                    }
                } else { Text("Memuat server…").font(.caption).foregroundColor(.white.opacity(0.6)) }
            }.aspectRatio(16/9, contentMode: .fit)

            if let d = detail {
                HStack {
                    Menu {
                        ForEach([Float(0.5), 0.75, 1, 1.25, 1.5, 2], id: \.self) { s in Button("\(s)x") { speed = s; player?.rate = s; player?.defaultRate = s } }
                    } label: { Text("\(speed, specifier: "%g")x").font(.system(size: 12, weight: .bold)).foregroundColor(.nGold) }
                    Menu {
                        ForEach(servers, id: \.self) { s in Button((s.quality.isEmpty ? s.type : s.quality) + (s.isDirect ? "" : " (embed)")) { selected = s } }
                    } label: { Text(selected.map { $0.quality.isEmpty ? "Auto" : $0.quality } ?? "Auto").font(.system(size: 12, weight: .bold)).foregroundColor(.nGold) }
                    Spacer()
                    Button { fav = Store.toggleFavorite(d.anime) } label: { Image(systemName: fav ? "heart.fill" : "heart").foregroundColor(.nGold) }
                    ShareLink(item: "Tonton \(d.anime.title) - NefuSoft") { Image(systemName: "square.and.arrow.up").foregroundColor(.white) }
                }.padding(.horizontal, 16).padding(.vertical, 8)

                ScrollView {
                    VStack(alignment: .leading, spacing: 14) {
                        Text(d.anime.title).font(.system(size: 20, weight: .black)).foregroundColor(.white)
                        Text("Episode \(currentEp?.index ?? "-")").font(.system(size: 12, weight: .bold)).foregroundColor(.nGold)
                        HStack { BadgeView(text: d.anime.type); BadgeView(text: d.anime.status) }
                        if !d.anime.genre.isEmpty { Text(d.anime.genre.replacingOccurrences(of: ",", with: " • ")).font(.system(size: 11)).foregroundColor(.white.opacity(0.6)) }
                        Text(d.anime.synopsis).font(.system(size: 12)).foregroundColor(.white.opacity(0.7)).lineLimit(expanded ? nil : 4).onTapGesture { expanded.toggle() }
                        Text("Daftar Episode").font(.system(size: 16, weight: .black)).foregroundColor(.white)
                        LazyVGrid(columns: [GridItem(.adaptive(minimum: 46), spacing: 8)], spacing: 8) {
                            ForEach(Array(d.episodes.reversed()), id: \.id) { ep in
                                Button { epId = ep.id } label: {
                                    Text(ep.index).font(.system(size: 12, weight: .black)).frame(maxWidth: .infinity, minHeight: 42)
                                        .background(ep.id == epId ? Color.nGold : Color.nBg).foregroundColor(ep.id == epId ? .black : .white.opacity(0.6)).cornerRadius(4)
                                }
                            }
                        }
                        if !recs.isEmpty {
                            Text("Rekomendasi").font(.system(size: 16, weight: .black)).foregroundColor(.white)
                            ScrollView(.horizontal, showsIndicators: false) { LazyHStack(alignment: .top, spacing: 10) { ForEach(recs) { a in
                                NavigationLink(value: AnimeRoute(id: a.id)) { CoverCard(title: a.title, img: a.poster, badge: a.type, sub: "").frame(width: 104) } } } }
                        }
                    }.padding(16)
                }
            } else { ProgressView().tint(.nGold).frame(maxHeight: .infinity) }
        }
        .background(Color.nBg).navigationBarTitleDisplayMode(.inline)
        .task {
            fav = Store.isFavorite(route.id)
            detail = await Api.detail(route.id)
            recs = Array(await Api.popular(1).prefix(8))
            if epId == nil {
                if let e = route.ep, !e.isEmpty { epId = e }
                else if let h = Store.historyFor(route.id), !h.str("episode_id").isEmpty { epId = h.str("episode_id") }
                else { epId = detail?.episodes.last?.id }
            }
        }
        .task(id: epId) {
            guard let id = epId else { return }
            stop(); servers = []; selected = nil
            servers = await Api.servers(id)
            selected = servers.first { $0.quality == "720p" && $0.isDirect } ?? servers.first { $0.quality == "720p" } ?? servers.first
        }
        .onChange(of: selected) { _ in startPlayer() }
        .onReceive(NotificationCenter.default.publisher(for: .AVPlayerItemDidPlayToEndTime)) { _ in
            guard let d = detail, let i = d.episodes.firstIndex(where: { $0.id == epId }), i > 0 else { return }
            epId = d.episodes[i - 1].id // auto-next
        }
        .onDisappear { stop() }
    }

    func startPlayer() {
        stop()
        guard let s = selected, s.isDirect, let url = URL(string: s.link) else { return }
        let p = AVPlayer(url: url)
        if let h = Store.historyFor(route.id), h.str("episode_id") == epId, h.dbl("current_time") > 5 {
            p.seek(to: CMTime(seconds: h.dbl("current_time"), preferredTimescale: 1))
        }
        observer = p.addPeriodicTimeObserver(forInterval: CMTime(seconds: 5, preferredTimescale: 1), queue: .main) { t in
            guard let d = detail, let id = epId, let dur = p.currentItem?.duration.seconds, dur.isFinite, dur > 0 else { return }
            Store.saveHistory(d.anime, epId: id, epIndex: currentEp?.index ?? "1", current: t.seconds, duration: dur)
        }
        player = p; p.play(); p.rate = speed
    }
    func stop() {
        if let o = observer { player?.removeTimeObserver(o); observer = nil }
        player?.pause(); player = nil
    }
}
