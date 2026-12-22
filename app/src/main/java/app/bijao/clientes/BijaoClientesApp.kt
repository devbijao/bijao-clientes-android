package app.bijao.clientes

import android.app.Application
import android.content.Context

/**
 * Sin DI framework a propósito (ni Hilt ni Koin) -- mismo criterio que
 * bijao-clientes-ios, que arma sus objetos a mano. Lo único que deja listo es el
 * contexto de la aplicación, que `AuthManager` necesita para la sesión cifrada.
 * `onCreate` corre antes que cualquier pantalla, así que llega primero.
 */
class BijaoClientesApp : Application() {
    override fun onCreate() {
        super.onCreate()
        contexto = applicationContext
    }

    companion object {
        lateinit var contexto: Context
            private set
    }
}
