package app.bijao.clientes.core.push

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.launch

/**
 * Lo que entrega Firebase Messaging (declarado en el manifiesto con
 * `com.google.firebase.MESSAGING_EVENT`).
 *
 * El backend manda `notification{title, body}` + `data{enlace, notificacion_id}`: con
 * la app en segundo plano Android lo muestra solo y aquí no llega nada. Este servicio
 * recibe el push cuando la app está abierta (la persona mostrando el QR en caja, por
 * ejemplo) y entonces lo mostramos nosotros.
 */
class ServicioPush : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        PushAndroid.alcance.launch { PushAndroid.tokenNuevo(token) }
    }

    override fun onMessageReceived(mensaje: RemoteMessage) {
        val titulo = mensaje.notification?.title ?: return
        AvisosPush.mostrar(
            this,
            titulo = titulo,
            cuerpo = mensaje.notification?.body,
            enlace = mensaje.data[AvisosPush.EXTRA_ENLACE],
            id = mensaje.data[AvisosPush.EXTRA_ID],
        )
    }
}
