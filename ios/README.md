# NefuSoft Anime – Aplikasi iPhone/iPad (SwiftUI)

Bahasa: **Swift + SwiftUI** (iOS 16+). Fitur sama dengan Android: Home, Explore, Ongoing, Schedule, Favorit, Riwayat,
player native (AVPlayer), Manga (browse/detail/pembaca), Donghua (embed lewat WKWebView kecil), dan backup/impor data
(file JSON yang kompatibel dengan versi Android).

## Build
Push ke folder `ios/` → GitHub Actions (macOS) membangun **IPA tanpa tanda tangan** dan memublikasikannya di
**Releases → ios-latest**.

## Cara pasang di iPhone
Apple mewajibkan IPA ditandatangani. Tanpa akun developer berbayar, pakai Apple ID gratis lewat:
- **Sideloadly** (Windows/Mac) atau **AltStore** — IPA ditandatangani ulang dengan Apple ID-mu, masa berlaku 7 hari lalu perlu diperbarui.
- Akun Apple Developer ($99/tahun) → bisa TestFlight/App Store, tidak kedaluwarsa.
Belum ada notifikasi latar belakang di iOS (iOS membatasi tugas latar belakang).
