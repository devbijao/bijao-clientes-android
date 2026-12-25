package app.bijao.clientes.core.models

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Espejo de `GET /api/app/historial` y `/historial/{id}` -- compras de la
 * persona en TODOS sus negocios, una sola línea de tiempo. Sin margen, costo
 * ni cajero: eso es del negocio, no del comprador. */
@Serializable
data class NegocioHistorial(
    val id: String,
    val nombre: String? = null,
    @SerialName("tipo_negocio") val tipoNegocio: String? = null,
)

@Serializable
data class Compra(
    val id: String,
    val negocio: NegocioHistorial,
    @SerialName("numero_factura") val numeroFactura: String? = null,
    val total: Double,
    val estado: String? = null,
    val fecha: String? = null,
)

@Serializable
data class HistorialResponse(val data: List<Compra>, val total: Int = 0)

@Serializable
data class ItemCompra(
    val nombre: String? = null,
    val cantidad: Double,
    /** Ya trae el total armado: base + adicionales. */
    @SerialName("precio_unitario") val precioUnitario: Double,
    val descuento: Double = 0.0,
    /** «Arma tu precio»: solo viene en las líneas que tienen adicionales. */
    val adicionales: AdicionalesLinea? = null,
)

/**
 * Los adicionales de una línea (§14 de `MDs/contrato_apps_negocios.md`):
 * `{base, items: [{nombre, grupo, cantidad, precio, precio_lista, minutos}]}`. La app
 * solo muestra qué incluye: el precio de la línea ya los suma, así que no hay
 * «Precio base».
 */
@Serializable
data class AdicionalesLinea(val items: List<AdicionalCompra> = emptyList()) {
    /** «Mediano · Francesa · 2 × Perla»; null si no hay nada que mostrar. */
    val incluye: String?
        get() = items.mapNotNull { a ->
            val nombre = a.nombre?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            // La cantidad sin decimales, como iOS y como la cantidad de la línea.
            if (a.cantidad > 1) "${"%.0f".format(a.cantidad)} × $nombre" else nombre
        }.joinToString(" · ").ifEmpty { null }
}

@Serializable
data class AdicionalCompra(
    val nombre: String? = null,
    val cantidad: Double = 1.0,
)

@Serializable
data class CompraDetalle(
    val id: String,
    val negocio: String? = null,
    @SerialName("negocio_slug") val negocioSlug: String? = null,
    @SerialName("numero_factura") val numeroFactura: String? = null,
    val fecha: String? = null,
    val estado: String? = null,
    val subtotal: Double,
    val descuento: Double,
    val total: Double,
    val items: List<ItemCompra> = emptyList(),
)
