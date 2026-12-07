# NefuSoft Anime – Aplikasi Android Native

Versi web tetap di root repo. Folder ini = aplikasi Android native (bukan WebView).

**Bahasa:** Kotlin (UI Jetpack Compose, jaringan, login) · Java (`NativeBridge.java`) · C (`checksum.c`) · C++ (`native-lib.cpp`, via JNI/NDK).

## Login Google native
Memakai Credential Manager → pemilih akun bawaan Android menampilkan akun Google yang sudah ada di HP (tanpa ketik email/password). ID token ditukar ke sesi Supabase yang sama dengan web.

Setup sekali:
1. Google Cloud Console → buat **OAuth Client ID tipe Web** (ini `GOOGLE_WEB_CLIENT_ID`) dan **tipe Android** (package `id.nefusoft.anime` + SHA-1 keystore).
2. Supabase → Auth → Providers → Google: tambahkan Web Client ID tadi ke *Authorized Client IDs* (aktifkan *Skip nonce check*).
3. GitHub → Settings → Secrets → Actions: isi `SUPABASE_URL`, `SUPABASE_ANON_KEY`, `GOOGLE_WEB_CLIENT_ID`.
4. Actions → **Build Android APK** → Run workflow → unduh APK dari Artifacts.

Build lokal: `cd android && SUPABASE_URL=... SUPABASE_ANON_KEY=... GOOGLE_WEB_CLIENT_ID=... gradle assembleDebug`
