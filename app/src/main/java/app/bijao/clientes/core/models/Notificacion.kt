package app.bijao.clientes.core.models

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Notificacion(
    val id: String,
    val tipo: String? = null,
    val titulo: String? = null,
    val cuerpo: String? = null,
    val enlace: String? = null,
    val leida: Boolean = false,
    @SerialName("created_at") val createdAt: String? = null,
) {
    /** Si el enlace apunta a una compra del historial (tipo `COMPRA`,
     * "Compra en {negocio} por $X" -- ver `avisar_compra` en el backend), el
     * id para abrir `CompraDetalleScreen` directo. El resto de los tipos
     * (SELLO, CASI, etc.) no tienen pantalla propia todavía, así que su fila
     * no navega a ningún lado. */
    val compraId: String?
        get() = enlace?.takeIf { it.startsWith("/historial/") }?.removePrefix("/historial/")

    /** Avisos de Contactos (solicitud recibida/aceptada, Fase S1) -- enlazan
     * directo a `/contactos`, abriendo `ContactosScreen`. */
    val esContactos: Boolean
        get() = enlace == "/contactos"

    /** Aviso "{nombre} te agregó a una cuenta 🧾" (Fase S3) -- el código de la
     * cuenta dividida para abrir su ficha pública en la web (no hay pantalla
     * nativa para *recibir* un link). */
    val cuentaDivididaCodigo: String?
        get() = enlace?.takeIf { it.startsWith("/dividir/") }?.removePrefix("/dividir/")

    /** Avisos de Créditos (recordatorio, pago confirmado/rechazado -- F2/F5)
     * enlazan directo a `/creditos/{id}`, abriendo `CreditoDetalleScreen`. */
    val creditoPublicId: String?
        get() = enlace?.takeIf { it.startsWith("/creditos/") }?.removePrefix("/creditos/")

    /** «¿Cómo te fue?» (tipo CALIFICAR: pedir la calificación o «{negocio} te
     * respondió») enlaza a `/calificar/{venta}`, abriendo `CalificarScreen`. */
    val calificarId: String?
        get() = enlace?.takeIf { it.startsWith("/calificar/") }?.removePrefix("/calificar/")

    /** Promoción de un negocio (tipo PROMOCION): el cupón es un bono de origen PROMOCION
     * y el aviso enlaza a `/beneficios/bonos/{id}`, que abre su detalle. */
    val bonoId: String?
        get() = enlace?.takeIf { it.startsWith("/beneficios/bonos/") }?.removePrefix("/beneficios/bonos/")
            ?.takeIf { it.isNotBlank() }

    /** Si el cupón no alcanzó a crearse, el aviso enlaza a `/beneficios` a secas. */
    val esBeneficios: Boolean
        get() = enlace == "/beneficios"
}

@Serializable
data class NotificacionesResponse(
    val data: List<Notificacion>,
    @SerialName("sin_leer") val sinLeer: Int = 0,
    val disponible: Boolean = true,
)

@Serializable
data class SinLeerResponse(@SerialName("sin_leer") val sinLeer: Int = 0)
