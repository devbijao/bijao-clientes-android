package app.bijao.clientes.core.push

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.bijao.clientes.MainActivity
import app.bijao.clientes.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Tocar un push abre su pantalla, con el mismo mapa que la bandeja de avisos
 * (`Notificacion.compraId`, `calificarId`, `bonoId`…): el backend manda la ruta en
 * `data.enlace`, la misma que usa la web. Sin enlace, Inicio.
 *
 * Llega por dos caminos y los dos terminan en [abrir]:
 * - **App en segundo plano o cerrada:** Android muestra el push solo y, al tocarlo,
 *   abre `MainActivity` con los `data` del mensaje como extras del intent.
 * - **App abierta:** Android no lo muestra; lo recibe `ServicioPush` y lo publica
 *   [mostrar] con los mismos extras.
 *
 * Si llega sin sesión, el enlace queda pendiente y `PrincipalScreen` lo abre apenas
 * termina el login, igual que `EnlacesEntrantes`.
 */
object AvisosPush {
    /** Las claves de `data` que manda `notificaciones_utils.enviar_push`. */
    const val EXTRA_ENLACE = "enlace"
    const val EXTRA_ID = "notificacion_id"

    private val _pendiente = MutableStateFlow<String?>(null)

    /** Enlace del push tocado ("" = sin enlace, va a Inicio); null = nada pendiente. */
    val pendiente: StateFlow<String?> = _pendiente.asStateFlow()

    /** Desde `MainActivity` (arranque y `onNewIntent`). Ignora los intents que no son de un push. */
    fun abrir(intent: Intent?) {
        val extras = intent?.extras ?: return
        // Reabrir la app desde Recientes repite el intent original: no es un toque nuevo.
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        val esPush = extras.containsKey(EXTRA_ENLACE) || extras.containsKey(EXTRA_ID) || extras.containsKey("google.message_id")
        if (!esPush) return
        _pendiente.value = extras.getString(EXTRA_ENLACE).orEmpty()
        // Que una recreación de la Activity no vuelva a abrir la misma pantalla.
        intent.removeExtra(EXTRA_ENLACE)
        intent.removeExtra(EXTRA_ID)
        intent.removeExtra("google.message_id")
    }

    /** Lo llama quien ya abrió la pantalla del push. */
    fun consumir() {
        _pendiente.value = null
    }

    /** Push recibido con la app abierta: se muestra igual que lo haría Android. */
    fun mostrar(context: Context, titulo: String, cuerpo: String?, enlace: String?, id: String?) {
        if (PushAndroid.necesitaPermiso()) return
        val codigo = (id ?: "$titulo$cuerpo").hashCode()
        val alTocar = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra(EXTRA_ENLACE, enlace.orEmpty())
            .putExtra(EXTRA_ID, id)
        val pendiente = PendingIntent.getActivity(
            context, codigo, alTocar, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val aviso = NotificationCompat.Builder(context, PushAndroid.CANAL)
            .setSmallIcon(R.drawable.ic_notificacion)
            .setColor(ContextCompat.getColor(context, R.color.bijao_azul))
            .setContentTitle(titulo)
            .setContentText(cuerpo)
            .setStyle(NotificationCompat.BigTextStyle().bigText(cuerpo))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendiente)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(codigo, aviso)
        } catch (e: SecurityException) {
            // El permiso se revocó entre la comprobación y el aviso: no hay nada que mostrar.
        }
    }
}
