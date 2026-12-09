package app.bijao.clientes.core.models

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Mi tarjeta profesional (Bijao Enlaces): `GET/PUT /api/app/tarjeta`
 * (`backend/routers/enlaces.py`, `_completar`). Se publica en `bijao.app/p/<handle>`.
 * La foto cae a la del perfil si la tarjeta no tiene propia.
 */
@Serializable
data class TarjetaContacto(
    val handle: String,
    val nombre: String? = null,
    val cargo: String? = null,
    val empresa: String? = null,
    @SerialName("empresa_url") val empresaUrl: String? = null,
    val bio: String? = null,
    @SerialName("foto_url") val fotoUrl: String? = null,
    val whatsapp: String? = null,
    @SerialName("whatsapp_legible") val whatsappLegible: String? = null,
    val email: String? = null,
    val web: String? = null,
    val linkedin: String? = null,
    val instagram: String? = null,
    val activa: Boolean = true,
) {
    val url: String get() = "https://bijao.app/p/$handle"
}

/**
 * Solo lo que cambió: `null` es el valor por omisión y no se serializa (encodeDefaults
 * apagado), así que un error en un campo no reescribe los demás. Vacío borra el campo.
 */
@Serializable
data class TarjetaUpdateInput(
    val handle: String? = null,
    val nombre: String? = null,
    val cargo: String? = null,
    val empresa: String? = null,
    @SerialName("empresa_url") val empresaUrl: String? = null,
    val bio: String? = null,
    val whatsapp: String? = null,
    val email: String? = null,
    val web: String? = null,
    val linkedin: String? = null,
    val instagram: String? = null,
    val activa: Boolean? = null,
)
