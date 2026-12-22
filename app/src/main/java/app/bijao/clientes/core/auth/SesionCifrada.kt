package app.bijao.clientes.core.auth

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Log
import io.github.jan.supabase.auth.SessionManager
import io.github.jan.supabase.auth.SettingsSessionManager
import io.github.jan.supabase.auth.exception.NoSessionFoundException
import io.github.jan.supabase.auth.user.UserSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * La sesión de Supabase guardada cifrada en el teléfono (punto 27 de `MEJORAS_ENERO.md`).
 * La misma clase va en Clientes y en Negocios: el alias de la llave y el archivo salen
 * del `packageName`.
 *
 * - **Cifrado:** AES-256-GCM con una llave del Android Keystore que no se puede exportar.
 *   El texto cifrado (IV + datos, en Base64) va en unas SharedPreferences aparte.
 *   `androidx.security:security-crypto` quedó deprecada en 2025, por eso no se usa.
 * - **Migración:** las versiones anteriores guardaban la sesión en claro con
 *   `SettingsSessionManager` (clave `session` de las preferencias por defecto). Si no hay
 *   sesión cifrada pero existe esa, se cifra, se guarda y se borra la vieja. Quien
 *   actualiza sigue dentro.
 * - **Si la llave falla** (por ejemplo, los datos llegaron a otro teléfono sin la
 *   llave), se borra lo guardado y la sesión queda cerrada, sin crash.
 * - **Nunca se guarda en claro.** Si no se puede cifrar, la sesión sigue en memoria y
 *   al próximo arranque toca entrar de nuevo. Cada guardado cifrado borra además la
 *   vieja, por si una migración fallida la dejó ahí.
 * - Como pide supabase-kt 3.x, [loadSession] lanza `NoSessionFoundException` cuando no
 *   hay sesión, y nunca otra cosa: el SDK atrapa justo esa al arrancar.
 */
class SesionCifrada(
    private val almacen: Almacen,
    private val cifrador: Cifrador,
    /** Donde las versiones anteriores dejaban la sesión en claro. Solo se lee para migrarla y se borra. */
    private val vieja: SessionManager,
    private val avisar: (String, Throwable) -> Unit = { mensaje, e -> Log.w(TAG, mensaje, e) },
) : SessionManager {

    /** Dónde queda el texto cifrado. */
    interface Almacen {
        fun leer(): String?
        fun guardar(valor: String)
        fun borrar()
    }

    /** Lanza una excepción si no puede: llave inválida, datos alterados, Keystore caído. */
    interface Cifrador {
        fun cifrar(texto: String): String
        fun descifrar(cifrado: String): String
    }

    private val candado = Mutex()

    override suspend fun saveSession(session: UserSession) {
        candado.withLock {
            try {
                cifrarYGuardar(session)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                avisar("No se pudo cifrar la sesión: queda solo en memoria", e)
                // Lo guardado antes trae un refresh token ya rotado: no sirve.
                almacen.borrar()
            }
            borrarVieja()
        }
    }

    override suspend fun loadSession(): UserSession = candado.withLock {
        val guardada = almacen.leer()
        val sesion = if (guardada == null) migrar() else descifrar(guardada)
        sesion ?: throw NoSessionFoundException()
    }

    override suspend fun deleteSession() {
        candado.withLock {
            almacen.borrar()
            borrarVieja()
        }
    }

    private fun cifrarYGuardar(sesion: UserSession) {
        almacen.guardar(cifrador.cifrar(json.encodeToString(UserSession.serializer(), sesion)))
    }

    private fun descifrar(guardada: String): UserSession? = try {
        json.decodeFromString(UserSession.serializer(), cifrador.descifrar(guardada))
    } catch (e: Exception) {
        avisar("No se pudo descifrar la sesión: queda cerrada", e)
        almacen.borrar()
        null
    }

    /** La sesión en claro de una versión anterior, si existe: se cifra y se borra la vieja. */
    private suspend fun migrar(): UserSession? {
        // `loadSessionOrNull` también devuelve null si la vieja no se puede leer.
        val sesion = vieja.loadSessionOrNull()
        if (sesion == null) {
            borrarVieja()
            return null
        }
        try {
            cifrarYGuardar(sesion)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            // Se deja la vieja para reintentar en el próximo arranque, en vez de sacar a la persona.
            avisar("No se pudo cifrar la sesión vieja: se reintenta al próximo arranque", e)
            return sesion
        }
        borrarVieja()
        return sesion
    }

    /** Quita la clave `session` en claro. Si falla, no hay nada que hacer: no rompe el arranque. */
    private suspend fun borrarVieja() {
        try {
            vieja.deleteSession()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            avisar("No se pudo borrar la sesión vieja", e)
        }
    }

    companion object {
        private const val TAG = "SesionCifrada"

        /** `encodeDefaults`: `expiresAt` tiene valor por defecto y tiene que quedar guardado. */
        private val json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

        /** La de producción: Keystore + preferencias propias + la sesión en claro de supabase-kt. */
        fun crear(context: Context): SesionCifrada {
            val nombre = "${context.packageName}.sesion"
            return SesionCifrada(
                almacen = AlmacenPreferencias(context.getSharedPreferences(nombre, Context.MODE_PRIVATE)),
                cifrador = CifradorKeystore(nombre),
                vieja = SettingsSessionManager(),
            )
        }
    }
}

private class AlmacenPreferencias(private val prefs: SharedPreferences) : SesionCifrada.Almacen {
    override fun leer(): String? = prefs.getString(CLAVE, null)
    override fun guardar(valor: String) = prefs.edit().putString(CLAVE, valor).apply()
    override fun borrar() = prefs.edit().remove(CLAVE).apply()

    private companion object {
        const val CLAVE = "sesion"
    }
}

private class CifradorKeystore(private val alias: String) : SesionCifrada.Cifrador {

    override fun cifrar(texto: String): String {
        val cifra = Cipher.getInstance(TRANSFORMACION)
        cifra.init(Cipher.ENCRYPT_MODE, llave())
        val datos = cifra.doFinal(texto.toByteArray(Charsets.UTF_8))
        return Base64.getEncoder().encodeToString(cifra.iv + datos)
    }

    override fun descifrar(cifrado: String): String {
        val bytes = Base64.getDecoder().decode(cifrado)
        require(bytes.size > LARGO_IV) { "Sesión cifrada incompleta" }
        val cifra = Cipher.getInstance(TRANSFORMACION)
        cifra.init(Cipher.DECRYPT_MODE, llave(), GCMParameterSpec(BITS_ETIQUETA, bytes, 0, LARGO_IV))
        return String(cifra.doFinal(bytes, LARGO_IV, bytes.size - LARGO_IV), Charsets.UTF_8)
    }

    /** La llave del Keystore; se crea la primera vez. Nunca sale del Keystore. */
    @Synchronized
    private fun llave(): SecretKey {
        val keystore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (keystore.getKey(alias, null) as? SecretKey)?.let { return it }
        val generador = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generador.init(
            KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generador.generateKey()
    }

    private companion object {
        const val KEYSTORE = "AndroidKeyStore"
        const val TRANSFORMACION = "AES/GCM/NoPadding"
        const val LARGO_IV = 12
        const val BITS_ETIQUETA = 128
    }
}
