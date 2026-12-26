package app.bijao.clientes

import android.os.Build
import android.view.WindowManager
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.fragment.app.FragmentActivity
import app.bijao.clientes.core.seguridad.BloqueoApp
import app.bijao.clientes.core.seguridad.PantallaBloqueo
import io.github.jan.supabase.auth.status.SessionStatus
import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import app.bijao.clientes.core.accesos.AccesosRapidos
import app.bijao.clientes.core.auth.AuthManager
import app.bijao.clientes.core.push.AvisosPush
import app.bijao.clientes.ui.root.RootScreen
import app.bijao.clientes.ui.theme.BijaoClientesTheme

/** `FragmentActivity` (que es una `ComponentActivity`) porque `BiometricPrompt`
 * la necesita para el bloqueo con huella (F4). */
class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        completarOAuthSiAplica(intent)
        // Solo en el arranque "de verdad": al recrearse la Activity (rotar,
        // modo oscuro) llega el mismo intent y reabriría el evento.
        if (savedInstanceState == null) {
            EnlacesEntrantes.abrir(intent)
            // Tocar un push con la app cerrada (F5): abre su pantalla tras el login.
            AvisosPush.abrir(intent)
            // Acceso del ícono o tile «Mi código» con la app cerrada.
            AccesosRapidos.abrir(intent)
        }
        BloqueoApp.iniciar(this)
        setContent {
            BijaoClientesTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val bloqueada by BloqueoApp.bloqueada.collectAsState()
                    val activado by BloqueoApp.activado.collectAsState()
                    val sesion by AuthManager.sessionStatus.collectAsState()
                    // Solo «sin sesión» quita el bloqueo. Mientras la sesión carga o no se
                    // puede renovar (sin red), sigue guardada y la app sigue bloqueada.
                    val sinSesion = sesion is SessionStatus.NotAuthenticated
                    LaunchedEffect(sinSesion, bloqueada) { if (sinSesion && bloqueada) BloqueoApp.sinSesion() }
                    // Con el bloqueo activo, la miniatura del selector de apps no muestra
                    // saldos ni contactos. Antes de Android 13 no hay cómo ocultar solo la
                    // miniatura: se usa FLAG_SECURE, que también impide las capturas de
                    // pantalla mientras el bloqueo esté activado. Los diálogos y las hojas
                    // lo heredan de la ventana de la Activity. Igual que en Negocios.
                    LaunchedEffect(activado) {
                        if (Build.VERSION.SDK_INT >= 33) {
                            setRecentsScreenshotEnabled(!activado)
                        } else if (activado) {
                            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                        } else {
                            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                        }
                    }
                    Box(Modifier.fillMaxSize()) {
                        RootScreen()
                        if (bloqueada && !sinSesion) PantallaBloqueo(pedirHuella = sesion !is SessionStatus.Initializing)
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        BloqueoApp.alVolver()
    }

    override fun onStop() {
        super.onStop()
        BloqueoApp.alIrAFondo()
    }

    // `launchMode="singleTask"` hace que el deep link de vuelta de Google (y
    // el App Link de un evento de Comunidad con la app ya abierta) reuse esta
    // misma Activity en vez de crear una nueva -- por eso el intent llega acá
    // y no a un `onCreate` nuevo.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        completarOAuthSiAplica(intent)
        EnlacesEntrantes.abrir(intent)
        AvisosPush.abrir(intent)
        AccesosRapidos.abrir(intent)
    }

    private fun completarOAuthSiAplica(intent: Intent) {
        AuthManager.completarOAuthDesdeIntent(intent) { error ->
            Log.e("OAuth", "No se pudo completar el login con Google", error)
        }
    }
}
