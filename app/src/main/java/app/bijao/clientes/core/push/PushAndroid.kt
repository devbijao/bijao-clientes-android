package app.bijao.clientes.core.push

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import app.bijao.clientes.core.auth.AuthManager
import app.bijao.clientes.core.network.ApiClient
import app.bijao.clientes.core.network.datoOLanzar
import com.google.android.gms.tasks.Task
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Cuerpo de `POST /api/app/push/fcm/registrar`. */
@Serializable
data class RegistroFcm(val token: String)

/**
 * Push nativo de Android con Firebase Cloud Messaging (F5 de
 * `MDs/plan_apps_release_b15_vc16.md`). Gemelo de `PushManager.swift`: registra el
 * token de este teléfono en el backend y lo borra cuando ya no debe recibir avisos.
 *
 * - **Cuándo hay token:** solo con la persona dentro, «Promociones y novedades»
 *   encendido y (Android 13+) el permiso concedido. La generación automática de
 *   Firebase está apagada en el manifiesto, así que antes de eso no se crea ningún
 *   ID del dispositivo.
 * - **Cuándo se borra:** al apagar el interruptor, al cerrar sesión y al eliminar la
 *   cuenta (`DELETE /push/fcm/registrar?token=`, con un tope de 4 s). Si el backend no
 *   lo confirma, se borra en Firebase y el DELETE se reintenta al entrar la próxima
 *   cuenta (ver [desregistrar]).
 * - **Al abrir la app** se vuelve a registrar: el backend actualiza `ultimo_uso_at` y,
 *   si Firebase rotó el token sin que la app estuviera viva, queda el nuevo.
 */
object PushAndroid {
    /** Canal de los avisos. El backend no manda canal: el manifiesto lo fija por defecto. */
    const val CANAL = "avisos"

    // Las mismas preferencias que ya usaba el interruptor de Perfil.
    private const val PREFS = "bijao_clientes"
    private const val CLAVE_ACTIVADAS = "notificaciones_activadas"
    private const val CLAVE_TOKEN = "fcm_token"
    /** Token cuyo DELETE no se confirmó al cerrar sesión: se reintenta al entrar. */
    private const val CLAVE_POR_BORRAR = "fcm_token_por_borrar"
    private const val CLAVE_PERMISO_PEDIDO = "permiso_notificaciones_pedido"
    private const val TAG = "Push"

    /** Lo más que «Cerrar sesión» espera al backend para borrar el token, como iOS. */
    private const val TOPE_DELETE_MS = 4_000L

    private lateinit var app: Context
    private val prefs get() = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Para lo que corre fuera de una pantalla (el token nuevo que entrega `ServicioPush`). */
    internal val alcance = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Desde `BijaoClientesApp.onCreate`: crea el canal antes de que llegue cualquier push. */
    fun iniciar(context: Context) {
        app = context.applicationContext
        val canal = NotificationChannel(CANAL, "Avisos", NotificationManager.IMPORTANCE_HIGH)
        app.getSystemService(NotificationManager::class.java).createNotificationChannel(canal)
    }

    /** «Promociones y novedades» en Perfil. Arranca encendido, como en iOS. */
    var activadas: Boolean
        get() = prefs.getBoolean(CLAVE_ACTIVADAS, true)
        set(valor) = prefs.edit().putBoolean(CLAVE_ACTIVADAS, valor).apply()

    /** Android 13+ pide permiso para mostrar notificaciones; antes basta con instalar la app. */
    fun necesitaPermiso(): Boolean = Build.VERSION.SDK_INT >= 33 &&
        ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED

    /**
     * Si hay que pedir el permiso al abrir la app. Como iOS, se pide una sola vez por
     * instalación; después solo vuelve a pedirse si la persona enciende el interruptor
     * en Perfil (y Android mismo deja de mostrarlo tras dos «No permitir»).
     */
    fun pedirAlAbrir(): Boolean {
        if (!activadas || !necesitaPermiso() || prefs.getBoolean(CLAVE_PERMISO_PEDIDO, false)) return false
        prefs.edit().putBoolean(CLAVE_PERMISO_PEDIDO, true).apply()
        return true
    }

    /** Pide (o reusa) el token y lo manda al backend. Sin sesión, apagado o sin permiso, no hace nada. */
    suspend fun registrar() {
        if (!activadas || necesitaPermiso() || AuthManager.accessToken == null) return
        try {
            val firebase = FirebaseMessaging.getInstance()
            firebase.isAutoInitEnabled = true
            enviar(firebase.token.esperar())
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.w(TAG, "No se pudo registrar el push", e)
        }
    }

    /** Firebase rotó el token (lo entrega `ServicioPush.onNewToken`). */
    suspend fun tokenNuevo(token: String) {
        if (!activadas || AuthManager.accessToken == null) return
        try {
            enviar(token)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.w(TAG, "No se pudo registrar el token nuevo", e)
        }
    }

    private suspend fun enviar(token: String) {
        ApiClient.service.registrarFcm(RegistroFcm(token)).datoOLanzar()
        prefs.edit().putString(CLAVE_TOKEN, token).apply()
    }

    /**
     * Deja de recibir push de esta cuenta en este teléfono (mismo criterio que ios#37).
     * Va ANTES de cerrar la sesión, porque el DELETE necesita el token de acceso, y
     * espera como mucho [TOPE_DELETE_MS]: «Cerrar sesión» no se queda colgado sin red.
     *
     * - Si el backend confirma el DELETE, el token se olvida y sigue vivo en Firebase:
     *   la próxima cuenta que entre lo vuelve a registrar a su nombre.
     * - Si no lo confirma (sin red, el tope, la cuenta ya borrada), el token queda
     *   pendiente para [reintentarBorrado] y se borra en Firebase, para que el teléfono
     *   deje de recibir los push de la cuenta que salió. La próxima cuenta recibe un token
     *   nuevo de `getToken()`.
     */
    suspend fun desregistrar() {
        val token = prefs.getString(CLAVE_TOKEN, null) ?: return
        FirebaseMessaging.getInstance().isAutoInitEnabled = false
        prefs.edit().remove(CLAVE_TOKEN).apply()
        if (borrarEnBackend(token)) return
        prefs.edit().putString(CLAVE_POR_BORRAR, token).apply()
        alcance.launch {
            try {
                FirebaseMessaging.getInstance().deleteToken().esperar()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.w(TAG, "No se pudo borrar el token en Firebase", e)
            }
        }
    }

    /** Al entrar una cuenta (desde `PrincipalScreen`, con el interruptor encendido o
     * apagado): reintenta el DELETE que [desregistrar] no pudo confirmar. */
    suspend fun reintentarBorrado() {
        val pendiente = prefs.getString(CLAVE_POR_BORRAR, null) ?: return
        if (borrarEnBackend(pendiente)) prefs.edit().remove(CLAVE_POR_BORRAR).apply()
    }

    /** `true` solo si el backend confirmó el DELETE dentro del tope. */
    private suspend fun borrarEnBackend(token: String): Boolean {
        if (AuthManager.accessToken == null) return false
        return try {
            withTimeoutOrNull(TOPE_DELETE_MS) {
                ApiClient.service.desregistrarFcm(token).datoOLanzar()
                true
            } ?: false
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.w(TAG, "No se pudo borrar el token en el backend", e)
            false
        }
    }
}

/** `Task` de Play Services como suspensión, sin sumar `kotlinx-coroutines-play-services`. */
private suspend fun <T> Task<T>.esperar(): T = suspendCancellableCoroutine { continuacion ->
    addOnCompleteListener { tarea ->
        if (tarea.isSuccessful) continuacion.resume(tarea.result)
        else continuacion.resumeWithException(tarea.exception ?: IllegalStateException("Firebase no respondió"))
    }
}
