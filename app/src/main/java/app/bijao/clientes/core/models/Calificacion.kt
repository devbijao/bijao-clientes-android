package app.bijao.clientes.core.models

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** «¿Cómo te fue?»: calificar una compra (F1 de `MDs/plan_apps_sincronia_web_dic2026.md`).
 * `GET /api/app/calificaciones/pendientes`: máx. 3, una por negocio, compras de los
 * últimos 7 días en negocios que lo activaron. */
@Serializable
data class CompraPorCalificar(
    val id: String,
    val negocio: String,
    val fecha: String,
    val total: Double = 0.0,
    @SerialName("con_sello") val conSello: Boolean = false,
)

/** `GET /api/app/calificar/{venta}`: sirve también después de los 7 días, para ver la
 * respuesta del negocio. */
@Serializable
data class CompraParaCalificar(
    val id: String,
    val negocio: String? = null,
    val fecha: String,
    val total: Double = 0.0,
    val productos: List<String?> = emptyList(),
    @SerialName("puede_calificar") val puedeCalificar: Boolean = false,
    @SerialName("con_sello") val conSello: Boolean = false,
    val calificacion: CalificacionHecha? = null,
)

@Serializable
data class CalificacionHecha(
    val estrellas: Int,
    val comentario: String? = null,
    val respuesta: String? = null,
    val sello: Boolean = false,
)

@Serializable
data class CalificarInput(val estrellas: Int, val comentario: String? = null)

@Serializable
data class CalificarRespuesta(val sello: Boolean = false)
