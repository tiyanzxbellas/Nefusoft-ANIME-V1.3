import SwiftUI
import UniformTypeIdentifiers

struct BackupDoc: FileDocument {
    static var readableContentTypes: [UTType] { [.json] }
    var data: Data
    init(data: Data) { self.data = data }
    init(configuration: ReadConfiguration) throws { data = configuration.file.regularFileContents ?? Data() }
    func fileWrapper(configuration: WriteConfiguration) throws -> FileWrapper { FileWrapper(regularFileWithContents: data) }
}

struct SettingsView: View {
    @State private var exporting = false
    @State private var importing = false
    @State private var message: String?
    @State private var doc = BackupDoc(data: Data())
    var body: some View {
        let watched = Store.watchedCount()
        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                SectionTitle(title: "Pengaturan")
                Text("Level \(userLevel(watched))").font(.system(size: 22, weight: .black)).foregroundColor(.nGold)
                Text("\(watched) episode ditonton • \(Store.favorites().count) favorit").font(.system(size: 12)).foregroundColor(.white.opacity(0.6))
                Text("Riwayat dan favorit tersimpan di aplikasi ini (di perangkatmu).").font(.system(size: 11)).foregroundColor(.white.opacity(0.4))
                Text("Backup data").font(.system(size: 16, weight: .black)).foregroundColor(.white).padding(.top, 16)
                Text("Simpan favorit & riwayat ke file, lalu pulihkan setelah install ulang atau pindah perangkat. File backup sama dengan versi Android.")
                    .font(.system(size: 11)).foregroundColor(.white.opacity(0.5))
                HStack {
                    Button("Ekspor Data") { doc = BackupDoc(data: Store.exportAll()); exporting = true }.buttonStyle(GoldButtonStyle())
                    Button("Impor Data") { importing = true }.padding(.horizontal, 16).padding(.vertical, 10).overlay(RoundedRectangle(cornerRadius: 8).stroke(Color.nGold)).foregroundColor(.nGold)
                }
            }.padding(20)
        }
        .background(Color.nBg).navigationTitle("Setting").navigationBarTitleDisplayMode(.inline)
        .fileExporter(isPresented: $exporting, document: doc, contentType: .json, defaultFilename: "nefusoft-backup") { r in
            if case .failure(let e) = r { message = "Gagal ekspor: \(e.localizedDescription)" } else { message = "Backup tersimpan" }
        }
        .fileImporter(isPresented: $importing, allowedContentTypes: [.json]) { r in
            switch r {
            case .success(let url):
                let ok = url.startAccessingSecurityScopedResource(); defer { if ok { url.stopAccessingSecurityScopedResource() } }
                do { let (f, h) = try Store.importAll(try Data(contentsOf: url)); message = "Impor selesai: \(f) favorit baru, \(h) riwayat diperbarui" }
                catch { message = "Gagal impor: \(error.localizedDescription)" }
            case .failure(let e): message = "Gagal impor: \(e.localizedDescription)"
            }
        }
        .alert(message ?? "", isPresented: Binding(get: { message != nil }, set: { if !$0 { message = nil } })) { Button("OK", role: .cancel) {} }
    }
}
