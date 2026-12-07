import Foundation
import SwiftSoup

struct Anime: Identifiable, Hashable {
    var id: String, title: String, poster: String, cover: String, status: String, type: String
    var synopsis = "", genre = "", time = ""
}
struct Episode: Hashable { let id: String, index: String }
struct Server: Hashable { let link: String, quality: String, type: String
    var isDirect: Bool { type == "direct" && !link.contains("embed=true") }
}
struct Detail { let anime: Anime; let episodes: [Episode] }

enum Net {
    static let session: URLSession = { let c = URLSessionConfiguration.default; c.timeoutIntervalForRequest = 12; return URLSession(configuration: c) }()
    static func data(_ url: String, headers: [String: String] = [:]) async throws -> Data {
        guard let u = URL(string: url) else { throw URLError(.badURL) }
        var r = URLRequest(url: u)
        for (k, v) in headers { r.setValue(v, forHTTPHeaderField: k) }
        let (d, resp) = try await session.data(for: r)
        if let h = resp as? HTTPURLResponse, !(200..<300).contains(h.statusCode) { throw URLError(.badServerResponse) }
        return d
    }
    static func json(_ url: String) async throws -> Any { try JSONSerialization.jsonObject(with: try await data(url)) }
    static func enc(_ s: String) -> String { s.addingPercentEncoding(withAllowedCharacters: .alphanumerics) ?? s }
}

// MARK: - Anime (apisoft.tiyan.my.id)
enum Api {
    static let base = "https://apisoft.tiyan.my.id/v1"

    static func toAnime(_ o: J) -> Anime {
        let cover = o.str("image_cover"), poster = o.str("image_poster")
        return Anime(id: o.str("id"), title: o.str("title"), poster: poster.isEmpty ? cover : poster, cover: cover.isEmpty ? poster : cover,
                     status: o.str("status"), type: o.str("type"), synopsis: o.str("synopsis"), genre: o.str("genre"), time: o.str("time"))
    }
    static func list(_ path: String) async -> [Anime] {
        guard let r = try? await Net.json(base + path) as? J, let a = r["data"] as? [J] else { return [] }
        return a.map(toAnime)
    }
    static func ongoing(_ page: Int = 0) async -> [Anime] { await list("/ongoing?page=\(page)") }
    static func popular(_ page: Int = 1) async -> [Anime] { await list("/popular?page=\(page)") }
    static func search(_ q: String, _ page: Int = 1) async -> [Anime] { await list("/search?q=\(Net.enc(q))&page=\(page)") }
    static func byGenres(_ ids: [String], _ page: Int = 1) async -> [Anime] {
        await list("/genre?" + ids.map { "id=\($0)" }.joined(separator: "&") + "&page=\(page)")
    }
    static func genres() async -> [(String, String)] {
        guard let r = try? await Net.json(base + "/genre") as? J, let a = r["data"] as? [J] else { return [] }
        return a.map { ($0.str("id"), $0.str("name").isEmpty ? $0.str("title") : $0.str("name")) }
    }
    static func schedule() async -> [String: [Anime]] {
        guard let r = try? await Net.json(base + "/schedule") as? J, let d = r["data"] as? J else { return [:] }
        var out: [String: [Anime]] = [:]
        for (k, v) in d { out[k] = ((v as? [J]) ?? []).map(toAnime) }
        return out
    }
    static func detail(_ id: String) async -> Detail? {
        guard let r = try? await Net.json(base + "/detail?id=\(id)") as? J, let d = r["data"] as? J else { return nil }
        let eps = ((d["episode_list"] as? [J]) ?? []).map { Episode(id: $0.str("id"), index: $0.str("index")) }
        return Detail(anime: toAnime(d), episodes: eps)
    }
    static func servers(_ epId: String) async -> [Server] {
        guard let r = try? await Net.json(base + "/episode?id=\(epId)") as? J, let d = r["data"] as? J, let a = d["server"] as? [J] else { return [] }
        let all = a.map { Server(link: $0.str("link"), quality: $0.str("quality"), type: $0.str("type")) }.filter { !$0.link.isEmpty }
        let mp4 = all.filter { $0.isDirect && $0.link.components(separatedBy: "?")[0].hasSuffix(".mp4") }
        if !mp4.isEmpty { return mp4 }
        let direct = all.filter { $0.type == "direct" }
        return direct.isEmpty ? all : direct
    }
}

let DAYS = ["MINGGU", "SENIN", "SELASA", "RABU", "KAMIS", "JUMAT", "SABTU"]
func todayKey() -> String { DAYS[Calendar.current.component(.weekday, from: Date()) - 1] }

// MARK: - Manga (komikindo.ch)
struct MangaItem: Identifiable, Hashable { var id: String { slug }; let slug, title, img, type, score, status, chapter: String }
struct MangaChapter: Hashable { let id, label: String }
struct MangaDetail { let title, cover, type, status, score, author, released, synopsis: String; let genres: [String]; let chapters: [MangaChapter] }

enum MangaApi {
    static let base = "https://komikindo.ch/wp-json/apk"
    static let worker = "https://cf.tiyanstores.workers.dev/?url="
    static func idFromUrl(_ u: String) -> String {
        guard let r = u.range(of: "[?&]id=([^&]+)", options: .regularExpression) else { return "" }
        return String(u[r]).replacingOccurrences(of: "?id=", with: "").replacingOccurrences(of: "&id=", with: "")
    }
    static func fetch(_ url: String) async throws -> Any {
        do { return try await Net.json(url) } catch { return try await Net.json(worker + Net.enc(url)) }
    }
    static func list(_ path: String) async -> [MangaItem] {
        guard let a = try? await fetch(base + path) as? [J] else { return [] }
        return a.compactMap { o in
            let s = idFromUrl(o.str("url")); if s.isEmpty { return nil }
            let ch = o.str("chapter").isEmpty ? ((o["data"] as? J)?.str("chapter") ?? "") : o.str("chapter")
            return MangaItem(slug: s, title: o.str("title"), img: o.str("img"), type: o.str("type").isEmpty ? "Manga" : o.str("type"),
                             score: o.str("score"), status: o.str("status"), chapter: ch)
        }
    }
    static func search(_ q: String, _ page: Int) async -> [MangaItem] { await list("/v2/search?s=\(Net.enc(q))&paged=\(page)") }
    static func filter(genre: String, type: String, page: Int) async -> [MangaItem] {
        var p = "/v2/filter?paged=\(page)"
        if !genre.isEmpty { p += "&genre=\(genre.lowercased())" }
        if !type.isEmpty { p += "&type=\(type)" }
        return await list(p)
    }
    static func detail(_ slug: String) async -> MangaDetail? {
        guard let arr = try? await fetch(base + "/v2/manga/\(slug)") as? [J], let o = arr.first else { return nil }
        let author = ((o["author"] as? [J])?.map { $0.str("name") }.joined(separator: ", ")) ?? o.str("author")
        let genres = ((o["genre"] as? [J]) ?? []).map { $0.str("name") }
        let chs = ((o["data"] as? [J]) ?? []).map { MangaChapter(id: idFromUrl($0.str("url")), label: $0.str("chapter")) }.filter { !$0.id.isEmpty }
        return MangaDetail(title: o.str("title"), cover: o.str("cover").isEmpty ? o.str("img") : o.str("cover"),
                           type: o.str("type").isEmpty ? "Manga" : o.str("type"), status: o.str("status").isEmpty ? "Ongoing" : o.str("status"),
                           score: o.str("score"), author: author, released: o.str("released"), synopsis: o.str("synopsis"), genres: genres, chapters: chs)
    }
    static func images(_ id: String) async -> [String] {
        guard let o = try? await fetch(base + "/v2/chapter/\(id)") as? J, let a = o["image"] as? [String] else { return [] }
        return a
    }
}

// MARK: - Donghua (anichin.moe, di-scrape)
struct DCard: Identifiable, Hashable { var id: String { url }; let title, url, poster, sub, status: String }
struct DEpisode: Hashable { let label, url, title, date: String }
struct DServer: Hashable { let name, url: String }
struct DDetail { let title, alt, poster, synopsis: String; let info: [(String, String)]; let genres: [String]; let episodes: [DEpisode] }
struct DWatch { let title: String; let servers: [DServer]; let seriesUrl: String; let downloads: [(String, [(String, String)])] }

extension Element {
    func q(_ s: String) -> Element? { try? select(s).first() }
    func qa(_ s: String) -> [Element] { (try? select(s).array()) ?? [] }
    func a(_ k: String) -> String { (try? attr(k)) ?? "" }
    var t: String { ((try? text()) ?? "").trimmingCharacters(in: .whitespacesAndNewlines) }
}

enum DonghuaApi {
    static let base = "https://anichin.moe"
    static let ua = "Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.0 Mobile/15E148 Safari/604.1"
    static func abs(_ u: String) -> String {
        if u.isEmpty { return "" }
        if u.hasPrefix("http") || u.hasPrefix("data:") { return u }
        if u.hasPrefix("//") { return "https:" + u }
        return base + (u.hasPrefix("/") ? "" : "/") + u
    }
    static func html(_ url: String) async throws -> String {
        let e = Net.enc(url)
        let candidates = [url, "https://cf.tiyanstores.workers.dev/?url=\(e)", "https://api.allorigins.win/raw?url=\(e)",
                          "https://api.codetabs.com/v1/proxy?quest=\(e)", "https://corsproxy.io/?url=\(e)"]
        for c in candidates {
            if let d = try? await Net.data(c, headers: ["User-Agent": ua, "Referer": base + "/"]), let s = String(data: d, encoding: .utf8),
               s.lowercased().contains("<html"), !s.contains("Just a moment") { return s }
        }
        throw URLError(.cannotLoadFromNetwork)
    }
    static func cards(_ doc: Document) -> [DCard] {
        var seen = Set<String>(); var out: [DCard] = []
        for el in doc.qa("article.bs, .listupd .bs, .bixbox .bs, .bsx, .listupd .utao, .animatpost, .serieslist li") {
            guard let a = el.q("a.tip[href], h2 a[href], h3 a[href], h4 a[href], a[title][href], a[href]") else { continue }
            let href = a.a("href"); if href.isEmpty || href == "#" { continue }
            let url = abs(href); if !seen.insert(url).inserted { continue }
            let img = el.q("img")
            var title = a.a("title"); if title.isEmpty { title = el.q(".tt, .title, h2, h3, h4")?.t ?? "" }; if title.isEmpty { title = img?.a("alt") ?? "" }
            if title.isEmpty { continue }
            let poster = ["src", "data-lazy-src", "data-src", "data-original"].map { img?.a($0) ?? "" }.first { !$0.isEmpty && !$0.hasPrefix("data:") } ?? ""
            out.append(DCard(title: title, url: url, poster: abs(poster), sub: el.q(".sb, .bt .sb")?.t ?? "", status: el.q(".epx, .epxs, .bt .epx, .limit")?.t ?? ""))
        }
        return out
    }
    static func archive(_ path: String) async -> [DCard] {
        guard let h = try? await html(base + path), let doc = try? SwiftSoup.parse(h, base) else { return [] }
        return cards(doc)
    }
    static func browsePath(page: Int, query: String, genre: String, category: String) -> String {
        let suffix = page > 1 ? "page/\(page)/" : ""
        if !query.trimmingCharacters(in: .whitespaces).isEmpty { return (page > 1 ? "/page/\(page)/" : "/") + "?s=" + Net.enc(query.trimmingCharacters(in: .whitespaces)) }
        if !genre.isEmpty { return "/genres/\(genre)/\(suffix)" }
        if category == "ongoing" || category == "completed" { return "/\(category)/\(suffix)" }
        return "/\(suffix)"
    }
    static func genres() async -> [(String, String)] {
        guard let h = try? await html(base + "/"), let doc = try? SwiftSoup.parse(h, base) else { return [] }
        var seen = Set<String>(); var out: [(String, String)] = []
        for a in doc.qa("a[href*=/genres/]") {
            let name = a.t; let slug = a.a("href").split(separator: "/").last.map(String.init) ?? ""
            if !name.isEmpty, !slug.isEmpty, seen.insert(slug).inserted { out.append((name, slug)) }
            if out.count >= 30 { break }
        }
        return out
    }
    static func episodes(_ doc: Document) -> [DEpisode] {
        doc.qa(".eplister ul li").compactMap { li in
            guard let a = li.q("a") else { return nil }
            return DEpisode(label: "Episode " + (li.q(".epl-num")?.t ?? ""), url: abs(a.a("href")), title: li.q(".epl-title")?.t ?? "", date: li.q(".epl-date")?.t ?? "")
        }
    }
    static func detail(_ url: String) async -> DDetail? {
        guard let h = try? await html(url), let doc = try? SwiftSoup.parse(h, base) else { return nil }
        var info: [(String, String)] = []
        for span in doc.qa(".spe span") {
            guard let b = span.q("b") else { continue }
            let k = b.t.replacingOccurrences(of: ":", with: "").trimmingCharacters(in: .whitespaces).lowercased()
            let v = span.t.replacingOccurrences(of: b.t, with: "").trimmingCharacters(in: .whitespaces)
            info.append((k, v))
        }
        let syn = (doc.q(".entry-content[itemprop=description]") ?? doc.q(".entry-content"))?.t ?? ""
        return DDetail(title: doc.q("h1.entry-title")?.t ?? doc.q("h1")?.t ?? "", alt: doc.q(".alter")?.t ?? "",
                       poster: abs(doc.q(".thumb img")?.a("src") ?? ""), synopsis: syn, info: info,
                       genres: doc.qa(".genxed a").map { $0.t }, episodes: episodes(doc))
    }
    static func watch(_ url: String) async -> (DWatch, [DEpisode])? {
        guard let h = try? await html(url), let doc = try? SwiftSoup.parse(h, base) else { return nil }
        let main = doc.q(".player-embed iframe")?.a("src") ?? doc.q("#embed_holder iframe")?.a("src") ?? ""
        var servers: [DServer] = doc.qa("select.mirror option").compactMap { opt in
            let v = opt.a("value"); if v.isEmpty { return nil }
            var pad = v; while pad.count % 4 != 0 { pad += "=" }
            let decoded = Data(base64Encoded: pad).flatMap { String(data: $0, encoding: .utf8) } ?? v
            var link = decoded
            if let r = decoded.range(of: "src=[\"']([^\"']+)[\"']", options: [.regularExpression, .caseInsensitive]) {
                link = String(decoded[r]).replacingOccurrences(of: "src=", with: "").trimmingCharacters(in: CharacterSet(charactersIn: "\"'"))
            }
            return DServer(name: opt.t, url: link)
        }
        if servers.isEmpty && !main.isEmpty { servers = [DServer(name: "Default", url: main)] }
        var dl: [(String, [(String, String)])] = []
        for el in doc.qa(".soraurlx") {
            guard let q = el.q("strong")?.t else { continue }
            let links = el.qa("a").map { ($0.t, $0.a("href")) }.filter { !$0.1.isEmpty }
            if !links.isEmpty { dl.append((q.uppercased(), links)) }
        }
        let series = doc.q(".naveps .nvsc a")?.a("href") ?? ""
        var eps: [DEpisode] = []
        if !series.isEmpty, let sh = try? await html(abs(series)), let sd = try? SwiftSoup.parse(sh, base) { eps = episodes(sd) }
        return (DWatch(title: doc.q("h1.entry-title")?.t ?? "", servers: servers, seriesUrl: abs(series), downloads: dl), eps)
    }
}
