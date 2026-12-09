package app.bijao.clientes.core.models

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Espejo de `_perfil_publico()` en `backend/routers/app_clientes.py` (monorepo
 * principal) -- mismo shape que `Perfil.swift` en bijao-clientes-ios.
 * Mantener los tres en sync si cambia el backend.
 */
@Serializable
data class Perfil(
    val id: String,
    val email: String? = null,
    val nombre: String? = null,
    val celular: String? = null,
    @SerialName("celular_verificado") val celularVerificado: Boolean = false,
    @SerialName("avatar_url") val avatarUrl: String? = null,
    /** Portada e «Info»: el perfil estilo WhatsApp (F2). */
    @SerialName("portada_url") val portadaUrl: String? = null,
    val bio: String? = null,
    /** El @ de Contactos (null = aún no tiene). */
    val usuario: String? = null,
    val intereses: List<String> = emptyList(),
    val ciudad: String? = null,
    @SerialName("consentimiento_datos") val consentimientoDatos: Boolean = false,
    /** Hay fichas unidas por el celular sin verificar: solo muestran sellos hasta verificarlo
     * (aviso de Historial, Bonos y Wallet). Solo lo trae `GET /perfil`. */
    @SerialName("vinculos_sin_verificar") val vinculosSinVerificar: Boolean? = null,
)

/** `POST /perfil/celular/codigo` y `/verificar` (routers/app_celular.py). */
@Serializable
data class PedirCodigoCelularInput(val celular: String)

@Serializable
data class VerificarCelularInput(val celular: String, val codigo: String)

@Serializable
data class Envelope<T>(val data: T)

@Serializable
data class RegistroInput(
    val nombre: String? = null,
    val celular: String? = null,
    val intereses: List<String> = emptyList(),
    val ciudad: String? = null,
    @SerialName("consentimiento_datos") val consentimientoDatos: Boolean,
)

@Serializable
data class RegistroResponse(
    val data: Perfil,
    @SerialName("negocios_vinculados") val negociosVinculados: Int? = null,
)

/** El celular se queda afuera a propósito: cambiarlo tiene reglas especiales
 * (invalida la verificación por SMS) que esta pantalla no necesita cubrir. */
@Serializable
data class PerfilUpdateInput(
    val nombre: String? = null,
    val intereses: List<String>? = null,
    val ciudad: String? = null,
    /** «Info» (máx. 140). Vacía la borra; null no la toca. */
    val bio: String? = null,
)

@Serializable
data class PortadaResponse(@SerialName("portada_url") val portadaUrl: String? = null)

@Serializable
data class AvatarResponse(@SerialName("avatar_url") val avatarUrl: String? = null)

/** Respuesta de `DELETE /api/app/cuenta` (derecho de supresión). */
@Serializable
data class EliminarCuentaResponse(
    val mensaje: String = "",
    @SerialName("auth_eliminado") val authEliminado: Boolean = false,
    val nota: String? = null,
)

/** Cuerpo de `POST /api/app/auth/codigo`: exactamente uno de los dos. */
@Serializable
data class PedirCodigoInput(
    val celular: String? = null,
    val email: String? = null,
)

@Serializable
data class PedirCodigoResponse(val ok: Boolean = false, val canal: String? = null)
