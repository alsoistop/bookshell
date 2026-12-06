package pt.ua.biblioteca

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Guarda a sessão do utilizador (token e nome) no telemóvel.
 * Os dados ficam cifrados com AES-256, ao contrário das SharedPreferences normais.
 */
class Session(context: Context) {

    private val appContext = context.applicationContext

    // Chave mestra guardada no Android Keystore (nunca sai do dispositivo)
    private val chaveMestra = MasterKey.Builder(appContext)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    private val prefs = EncryptedSharedPreferences.create(
        appContext,
        "sessao",
        chaveMestra,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,     // cifra os nomes das chaves
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM    // cifra os valores
    )

    /** Token devolvido pelo login; null significa que não há sessão iniciada. */
    var token: String?
        get() = prefs.getString("token", null)
        set(valor) = prefs.edit().putString("token", valor).apply()

    /** Nome do utilizador autenticado. */
    var nome: String?
        get() = prefs.getString("nome", null)
        set(valor) = prefs.edit().putString("nome", valor).apply()

    /** Termina a sessão local (apaga tudo o que estava guardado). */
    fun clear() = prefs.edit().clear().apply()
}
