package app.bijao.clientes.core.widget

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Lo mínimo que el widget necesita para pintar una tarjeta. Es el gemelo de
 * `TarjetaWidgetSnapshot.swift` de iOS, con los mismos campos.
 *
 * La app lo escribe cada vez que carga Beneficios y una vez al abrir. El widget solo lo
 * lee: nunca va a la red, igual que en iOS. Al cerrar sesión se borra, para que el
 * widget no siga mostrando la tarjeta de la cuenta anterior.
 */
@Serializable
data class TarjetaWidgetSnapshot(
    val negocioNombre: String,
    val premioTexto: String? = null,
    val saldo: Int,
    val meta: Int,
    /** El color de la tarjeta que eligió el negocio (hex); null = el de Bijao. */
    val color: String? = null,
    /** Hay un premio de tarjeta sin usar en Bonos. */
    val premioListo: Boolean = false,
) {
    val faltan: Int get() = maxOf(0, meta - saldo)

    companion object {
        private const val PREFS = "bijao_clientes"
        private const val CLAVE = "widget_tarjeta_destacada"

        // Propio y no el de ApiClient: el widget se pinta sin arrancar Retrofit ni OkHttp.
        private val json = Json { ignoreUnknownKeys = true }

        fun guardar(context: Context, snapshot: TarjetaWidgetSnapshot?) {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            if (snapshot == null) prefs.remove(CLAVE)
            else prefs.putString(CLAVE, json.encodeToString(serializer(), snapshot))
            prefs.apply()
        }

        fun cargar(context: Context): TarjetaWidgetSnapshot? {
            val texto = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(CLAVE, null) ?: return null
            return runCatching { json.decodeFromString(serializer(), texto) }.getOrNull()
        }
    }
}
