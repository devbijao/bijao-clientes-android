package app.bijao.clientes.core.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.Window
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

/**
 * Mientras [activo] sea true, la pantalla de la app va al brillo máximo, para que el
 * lector de caja lea el QR. Solo cambia esta ventana: el brillo del teléfono queda igual
 * y vuelve solo apenas pasa una de estas cosas:
 * - la pantalla que lo pidió sale de la composición (la persona se fue de Inicio);
 * - la app pasa a segundo plano ([onApagar], para que quien lo pidió lo baje también).
 */
@Composable
fun BrilloMaximo(activo: Boolean, onApagar: () -> Unit) {
    val ventana = LocalContext.current.buscarActivity()?.window
    val ciclo = LocalLifecycleOwner.current.lifecycle
    val apagar by rememberUpdatedState(onApagar)
    DisposableEffect(activo, ventana, ciclo) {
        if (!activo || ventana == null) return@DisposableEffect onDispose {}
        ventana.brillo(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL)
        val observador = LifecycleEventObserver { _, evento ->
            if (evento == Lifecycle.Event.ON_STOP) apagar()
        }
        ciclo.addObserver(observador)
        onDispose {
            ciclo.removeObserver(observador)
            ventana.brillo(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE)
        }
    }
}

private fun Window.brillo(valor: Float) {
    attributes = attributes.apply { screenBrightness = valor }
}

/** La Activity detrás de un contexto de Compose (que puede venir envuelto). */
internal tailrec fun Context.buscarActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.buscarActivity()
    else -> null
}
