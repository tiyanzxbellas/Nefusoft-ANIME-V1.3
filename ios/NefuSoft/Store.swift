import Foundation

typealias J = [String: Any]

extension Dictionary where Key == String, Value == Any {
    func str(_ k: String) -> String {
        if let s = self[k] as? String { return s }
        if let n = self[k] as? NSNumber { return n.stringValue }
        return ""
    }
    func dbl(_ k: String) -> Double {
        if let n = self[k] as? NSNumber { return n.doubleValue }
        if let s = self[k] as? String { return Double(s) ?? 0 }
        return 0
    }
}

/// Favorit & riwayat lokal. Format JSON SAMA dengan versi Android, jadi file backup bisa dipakai lintas platform.
enum Store {
    private static func read(_ key: String) -> [J] {
        guard let s = UserDefaults.standard.string(forKey: key), let d = s.data(using: .utf8),
              let a = try? JSONSerialization.jsonObject(with: d) as? [J] else { return [] }
        return a
    }
    private static func write(_ key: String, _ list: [J]) {
        if let d = try? JSONSerialization.data(withJSONObject: list), let s = String(data: d, encoding: .utf8) {
            UserDefaults.standard.set(s, forKey: key)
        }
    }
    private static func now() -> String { ISO8601DateFormatter().string(from: Date()) }

    static func favorites() -> [J] { read("favorites").sorted { $0.str("added_at") > $1.str("added_at") } }
    static func isFavorite(_ id: String) -> Bool { read("favorites").contains { $0.str("anime_id") == id } }
    @discardableResult static func toggleFavorite(_ a: Anime) -> Bool {
        var list = read("favorites")
        if let i = list.firstIndex(where: { $0.str("anime_id") == a.id }) { list.remove(at: i); write("favorites", list); return false }
        list.append(["anime_id": a.id, "anime_slug": slug(a.title), "anime_title": a.title, "anime_image": a.poster,
                     "type": a.type, "status": a.status, "added_at": now()])
        write("favorites", list); return true
    }
    static func removeFavorite(_ id: String) { write("favorites", read("favorites").filter { $0.str("anime_id") != id }) }

    static func history() -> [J] { read("history").sorted { $0.str("updated_at") > $1.str("updated_at") } }
    static func historyFor(_ animeId: String) -> J? { history().first { $0.str("anime_id") == animeId } }
    static func saveHistory(_ a: Anime, epId: String, epIndex: String, current: Double, duration: Double) {
        var list = read("history").filter { !($0.str("anime_id") == a.id && $0.str("episode_index") == epIndex) }
        list.append(["anime_id": a.id, "anime_slug": slug(a.title), "anime_title": a.title, "anime_image": a.poster,
                     "episode_index": epIndex, "episode_id": epId, "current_time": current, "duration": duration, "updated_at": now()])
        write("history", list)
    }
    static func removeAnimeHistory(_ id: String) { write("history", read("history").filter { $0.str("anime_id") != id }) }
    static func watchedCount() -> Int { read("history").count }

    // Backup / restore
    static func exportAll() -> Data {
        let root: J = ["app": "nefusoft-anime", "version": 1, "exported_at": now(), "favorites": read("favorites"), "history": read("history")]
        return (try? JSONSerialization.data(withJSONObject: root, options: [.prettyPrinted])) ?? Data()
    }
    static func importAll(_ data: Data) throws -> (Int, Int) {
        guard let root = try JSONSerialization.jsonObject(with: data) as? J, root.str("app") == "nefusoft-anime" else {
            throw NSError(domain: "nefusoft", code: 1, userInfo: [NSLocalizedDescriptionKey: "File bukan backup NefuSoft"])
        }
        var favs = read("favorites"); var addedF = 0
        for f in (root["favorites"] as? [J]) ?? [] where !favs.contains(where: { $0.str("anime_id") == f.str("anime_id") }) { favs.append(f); addedF += 1 }
        write("favorites", favs)
        var hist = read("history"); var addedH = 0
        for h in (root["history"] as? [J]) ?? [] {
            if let i = hist.firstIndex(where: { $0.str("anime_id") == h.str("anime_id") && $0.str("episode_index") == h.str("episode_index") }) {
                if h.str("updated_at") > hist[i].str("updated_at") { hist[i] = h; addedH += 1 }
            } else { hist.append(h); addedH += 1 }
        }
        write("history", hist)
        return (addedF, addedH)
    }
}

/// Sama dengan logika slug di versi web / Android (C++).
func slug(_ s: String) -> String {
    var out = ""; var dash = false
    for ch in s.lowercased() {
        if ch.isASCII && (ch.isLetter || ch.isNumber) { out.append(ch); dash = false }
        else if !dash && !out.isEmpty { out.append("-"); dash = true }
    }
    while out.hasSuffix("-") { out.removeLast() }
    return out
}

/// Level pengguna: level L butuh L*(L-1) episode (sama dengan web & Android).
func userLevel(_ watched: Int) -> Int {
    var level = 1
    while level * (level - 1) <= watched { level += 1 }
    return level - 1
}
