package app.bijao.clientes.core.accesos

import android.content.Context
import android.content.Intent
import app.bijao.clientes.core.ui.buscarActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate

/**
 * «Mi código en un toque» (extra nativo 1, aprobado por Harold el 2026-12-25). Hay dos
 * formas de abrir `MainActivity` con una de estas acciones:
 * - los accesos que salen al mantener presionado el ícono (`res/xml/accesos_rapidos.xml`);
 * - el tile de Ajustes rápidos ([TileMiCodigo]).
 *
 * Los textos, los destinos y el brillo son los mismos de iOS (Centro de control, botón
 * de Acción y accesos del ícono).
 *
 * El destino espera a que haya sesión y a que se quite el bloqueo con huella. Después:
 * - `PrincipalScreen` lo toma de [pendiente] y cambia de pestaña;
 * - la pantalla de destino lo recibe en [enPantalla] y hace lo suyo: Inicio sube el
 *   brillo, Beneficios abre la pestaña Bonos y Explorar pide la ubicación.
 *
 * Los accesos estáticos del ícono arrancan con `FLAG_ACTIVITY_CLEAR_TASK`. La Activity
 * vieja se cierra, pero su composición sigue viva un momento después del `onCreate` de
 * la nueva. Por eso [tomarPendiente] y [tomar] ignoran a una Activity que se está
 * cerrando: si no, el acceso se lo quedaría la pantalla vieja (el brillo subía en la
 * ventana que se cerraba).
 */
object AccesosRapidos {
    enum class Destino { CODIGO, BONOS, CERCA }

    const val ACCION_CODIGO = "app.bijao.clientes.accion.MI_CODIGO"
    const val ACCION_BONOS = "app.bijao.clientes.accion.MIS_BONOS"
    const val ACCION_CERCA = "app.bijao.clientes.accion.CERCA_DE_MI"

    private val _pendiente = MutableStateFlow<Destino?>(null)

    /** El acceso tocado, mientras `PrincipalScreen` no lo haya abierto. */
    val pendiente: StateFlow<Destino?> = _pendiente.asStateFlow()

    private val _enPantalla = MutableStateFlow<Destino?>(null)

    /** Lo que le falta hacer a la pantalla de destino, ya abierta. */
    val enPantalla: StateFlow<Destino?> = _enPantalla.asStateFlow()

    /** Lo llama `MainActivity`, al arrancar y en `onNewIntent`. Si el intent no es de un acceso, no hace nada. */
    fun abrir(intent: Intent?) {
        if (intent == null) return
        // Reabrir la app desde Recientes repite el intent original: no es un toque nuevo.
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        _pendiente.value = when (intent.action) {
            ACCION_CODIGO -> Destino.CODIGO
            ACCION_BONOS -> Destino.BONOS
            ACCION_CERCA -> Destino.CERCA
            else -> return
        }
    }

    /** Para `PrincipalScreen`: el acceso pendiente, si esta composición es de la Activity viva. */
    fun tomarPendiente(context: Context): Destino? {
        if (seCierra(context)) return null
        return _pendiente.getAndUpdate { null }
    }

    /** `PrincipalScreen` ya cambió de pestaña: lo que falta queda para la pantalla de destino. */
    fun llegar(destino: Destino) {
        _enPantalla.value = destino
    }

    /** Para la pantalla de destino: true si le toca hacer lo suyo (y ya nadie más lo hará). */
    fun tomar(context: Context, destino: Destino): Boolean =
        !seCierra(context) && _enPantalla.compareAndSet(destino, null)

    private fun seCierra(context: Context): Boolean = context.buscarActivity()?.isFinishing == true
}
