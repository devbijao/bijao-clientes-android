package app.bijao.clientes

import android.app.Application
import android.content.Context
import app.bijao.clientes.core.push.PushAndroid

/**
 * Sin DI framework a propósito (ni Hilt ni Koin) -- mismo criterio que
 * bijao-clientes-ios, que arma sus objetos a mano. `onCreate` corre antes que
 * cualquier pantalla y también cuando quien despierta el proceso es Firebase, así
 * que aquí queda listo lo que se necesita a nivel de aplicación:
 *
 * - el contexto que `AuthManager` usa para la sesión cifrada;
 * - el push (F5): el canal de avisos tiene que existir antes de que llegue el primero.
 */
class BijaoClientesApp : Application() {
    override fun onCreate() {
        super.onCreate()
        contexto = applicationContext
        PushAndroid.iniciar(this)
    }

    companion object {
        lateinit var contexto: Context
            private set
    }
}
