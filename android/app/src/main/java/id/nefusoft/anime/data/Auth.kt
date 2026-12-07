package id.nefusoft.anime.data

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import id.nefusoft.anime.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

data class Session(val email: String, val name: String, val avatar: String, val accessToken: String)

/**
 * Login Google NATIVE: memakai pemilih akun bawaan Android (Credential Manager),
 * jadi akun yang sudah ada di HP terdeteksi tanpa mengetik email/password.
 * ID token Google ditukar ke sesi Supabase (backend yang sama dengan versi web).
 */
object Auth {
    private const val PREF = "nefusoft_auth"

    fun saved(ctx: Context): Session? {
        val p = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        val t = p.getString("token", null) ?: return null
        return Session(p.getString("email", "") ?: "", p.getString("name", "") ?: "", p.getString("avatar", "") ?: "", t)
    }

    fun signOut(ctx: Context) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().clear().apply()

    /** Harus dipanggil dengan Activity context agar dialog pemilih akun bisa tampil. */
    suspend fun signInWithGoogle(activityCtx: Context): Session {
        require(BuildConfig.GOOGLE_WEB_CLIENT_ID.isNotEmpty()) { "GOOGLE_WEB_CLIENT_ID belum diisi" }
        val option = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false) // tampilkan SEMUA akun Google di perangkat
            .setServerClientId(BuildConfig.GOOGLE_WEB_CLIENT_ID)
            .setAutoSelectEnabled(false)
            .build()
        val result = CredentialManager.create(activityCtx)
            .getCredential(activityCtx, GetCredentialRequest.Builder().addCredentialOption(option).build())
        val cred = result.credential
        if (cred !is CustomCredential || cred.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL)
            error("Kredensial tidak didukung")
        val google = GoogleIdTokenCredential.createFrom(cred.data)

        val token = withContext(Dispatchers.IO) {
            val body = JSONObject().put("provider", "google").put("id_token", google.idToken).toString()
            val req = Request.Builder()
                .url("${BuildConfig.SUPABASE_URL}/auth/v1/token?grant_type=id_token")
                .addHeader("apikey", BuildConfig.SUPABASE_ANON_KEY)
                .post(body.toRequestBody("application/json".toMediaType())).build()
            Api.http.newCall(req).execute().use {
                val json = JSONObject(it.body?.string() ?: "{}")
                json.optString("access_token").ifEmpty { error(json.optString("msg", "Login gagal")) }
            }
        }
        val s = Session(google.id, google.displayName ?: google.id, google.profilePictureUri?.toString() ?: "", token)
        activityCtx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putString("token", s.accessToken).putString("email", s.email)
            .putString("name", s.name).putString("avatar", s.avatar).apply()
        return s
    }
}
