# NefuSoft Anime – Aplikasi Android Native

Versi web tetap di root repo. Folder ini = aplikasi Android native (bukan WebView, kecuali kotak video embed Donghua).

**Bahasa:** Kotlin (UI Jetpack Compose, jaringan), Java (`NativeBridge.java`), C (`checksum.c`), C++ (`native-lib.cpp`) via JNI/NDK.

- Favorit & riwayat tonton disimpan lokal di aplikasi.
- Notifikasi pembaruan anime/manga/donghua lewat WorkManager (±15 menit).

## Build & rilis
Push ke folder `android/` → GitHub Actions membangun APK dan memperbaruinya di **Releases → android-latest**.
APK ditandatangani dengan keystore tetap dari GitHub Secrets (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`),
dan `versionCode` naik otomatis (nomor run), sehingga update bisa langsung ditimpa tanpa uninstall.
**Simpan cadangan keystore — kalau hilang, update tidak bisa menimpa versi lama.**
