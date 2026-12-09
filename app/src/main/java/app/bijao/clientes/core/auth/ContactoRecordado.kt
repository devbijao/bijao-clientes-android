package app.bijao.clientes.core.auth

import android.content.Context

/**
 * El celular o correo con el que se entró la última vez en este teléfono: el
 * login lo ofrece como «Enviar código a +57 300 •••• 567», de un toque.
 * Puerto de `ContactoRecordado.swift` (iOS) y de `ContactoClientes` en
 * `frontend/lib/cuentasRecordadas.ts`: mismas reglas (90 días de vida, se valida
 * al leer) y mismas máscaras.
 *
 * Se olvida con la X de la tarjeta y al eliminar la cuenta; cerrar sesión no
 * lo borra, que es justo cuando sirve.
 */
data class ContactoRecordado(val porCelular: Boolean, val valor: String, val usado: Long) {

    /** «+57 300 •••• 567» o «jua•••@gmail.com». */
    val enmascarado: String get() = if (porCelular) enmascararCelular(valor) else enmascararCorreo(valor)

    companion object {
        private const val PREFS = "bijao.contactoRecordado"
        private const val METODO = "metodo"
        private const val VALOR = "valor"
        private const val USADO = "usado"
        private const val VIDA_MS = 90L * 24 * 60 * 60 * 1000

        fun leer(context: Context, ahora: Long = System.currentTimeMillis()): ContactoRecordado? {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val metodo = prefs.getString(METODO, null) ?: return null
            val c = ContactoRecordado(metodo == "celular", prefs.getString(VALOR, "") ?: "", prefs.getLong(USADO, 0))
            if (!esValido(c.porCelular, c.valor) || ahora - c.usado >= VIDA_MS) {
                olvidar(context)
                return null
            }
            return c
        }

        fun recordar(context: Context, porCelular: Boolean, valor: String) {
            val limpio = if (porCelular) valor.filter(Char::isDigit).takeLast(10) else valor.trim().lowercase()
            if (!esValido(porCelular, limpio)) return
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(METODO, if (porCelular) "celular" else "correo")
                .putString(VALOR, limpio)
                .putLong(USADO, System.currentTimeMillis())
                .apply()
        }

        fun olvidar(context: Context) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
        }

        private fun esValido(porCelular: Boolean, valor: String): Boolean =
            if (porCelular) valor.length == 10 && valor.startsWith("3") && valor.all(Char::isDigit)
            else valor.contains("@")

        fun enmascararCelular(digitos: String): String {
            val d = digitos.filter(Char::isDigit).takeLast(10)
            return "+57 ${d.take(3)} •••• ${d.takeLast(3)}"
        }

        fun enmascararCorreo(correo: String): String {
            val partes = correo.split("@", limit = 2)
            if (partes.size != 2) return "•••"
            val usuario = partes[0]
            val visible = if (usuario.length > 4) usuario.take(3) else usuario.take(1)
            return "$visible•••@${partes[1]}"
        }
    }
}
