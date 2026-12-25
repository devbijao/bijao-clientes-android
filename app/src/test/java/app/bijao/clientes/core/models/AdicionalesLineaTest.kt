package app.bijao.clientes.core.models

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** «Incluye: …» de Arma tu precio (C1), con el formato del §14 de `contrato_apps_negocios.md`. */
class AdicionalesLineaTest {
    private val json = Json { ignoreUnknownKeys = true }

    private fun item(texto: String): ItemCompra = json.decodeFromString(ItemCompra.serializer(), texto)

    @Test
    fun armaElTextoComoElContrato() {
        val linea = item(
            """{"nombre": "Granizado", "cantidad": 1, "precio_unitario": 52000,
               "adicionales": {"base": 45000, "items": [
                 {"nombre": "Mediano", "grupo": "Tamaño", "cantidad": 1, "precio": 3000, "precio_lista": 3000, "minutos": 0},
                 {"nombre": "Francesa", "grupo": "Decoración", "cantidad": 1, "precio": 1000},
                 {"nombre": "Perla", "grupo": "Toppings", "cantidad": 2, "precio": 1500}]}}""",
        )
        assertEquals("Mediano · Francesa · 2 × Perla", linea.adicionales?.incluye)
    }

    @Test
    fun sinAdicionalesNoHayLinea() {
        assertNull(item("""{"nombre": "Granizado", "cantidad": 1, "precio_unitario": 45000}""").adicionales)
        assertNull(item("""{"cantidad": 1, "precio_unitario": 1, "adicionales": {"base": 1, "items": []}}""").adicionales?.incluye)
    }

    @Test
    fun ignoraItemsSinNombre() {
        val linea = item(
            """{"cantidad": 1, "precio_unitario": 1, "adicionales": {"items": [{"nombre": " ", "cantidad": 3}, {"cantidad": 1}]}}""",
        )
        assertNull(linea.adicionales?.incluye)
    }
}
