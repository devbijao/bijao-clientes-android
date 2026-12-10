package app.bijao.clientes

import android.app.Application
import app.bijao.clientes.core.push.PushAndroid

/**
 * Sin DI framework a propósito (ni Hilt ni Koin) -- mismo criterio que
 * bijao-clientes-ios, que arma sus objetos a mano. `AuthManager` es un
 * `object` (singleton de Kotlin) que no necesita que nada lo inicialice
 * desde acá.
 *
 * Lo único que arranca aquí es el push (F5): el canal de avisos tiene que existir
 * antes de que llegue el primero, y `PushAndroid` necesita el contexto de la app
 * también cuando quien despierta el proceso es Firebase y no una pantalla.
 */
class BijaoClientesApp : Application() {
    override fun onCreate() {
        super.onCreate()
        PushAndroid.iniciar(this)
    }
}
