package app.bijao.clientes.core.widget

import android.content.Context
import app.bijao.clientes.core.models.Bono
import app.bijao.clientes.core.models.Tarjeta
import app.bijao.clientes.core.network.ApiClient
import app.bijao.clientes.core.network.datoOLanzar
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/**
 * Punto único para refrescar el widget, gemelo de `ActualizarWidget.swift`. Si hay un
 * premio de tarjeta sin usar en Bonos, el widget lo anuncia. Si no, muestra la tarjeta
 * más cerca del premio.
 *
 * Lo llaman `BeneficiosScreen` después de cargar y `PrincipalScreen` una vez al abrir.
 * Sin esto último, alguien que nunca entra a Beneficios nunca le daría datos al widget.
 */
fun actualizarWidgetBeneficios(context: Context, tarjetas: List<Tarjeta>, bonos: List<Bono>) {
    val premio = premiosDeTarjeta(bonos).firstOrNull()
    val candidata = tarjetas.filterNot { it.agotada }.minByOrNull { it.faltan }
    val snapshot = when {
        premio != null -> {
            val t = tarjetas.firstOrNull { it.recompensaId == premio.tarjeta }
            TarjetaWidgetSnapshot(
                negocioNombre = t?.negocio?.nombre ?: "Bijao",
                premioTexto = t?.textoPremio ?: premio.nombre,
                saldo = t?.saldo ?: 0,
                meta = t?.meta ?: 0,
                color = t?.color ?: premio.color,
                premioListo = true,
            )
        }
        candidata != null -> TarjetaWidgetSnapshot(
            negocioNombre = candidata.negocio.nombre ?: "Bijao",
            premioTexto = candidata.textoPremio,
            saldo = candidata.saldo,
            meta = candidata.meta,
            color = candidata.color,
        )
        else -> null
    }
    TarjetaWidgetSnapshot.guardar(context, snapshot)
    WidgetTarjeta.actualizar(context)
}

/** Premios de tarjeta aún sin usar, el más nuevo primero (la misma regla de Beneficios). */
private fun premiosDeTarjeta(bonos: List<Bono>): List<Bono> =
    bonos.filter { it.origen == "FIDELIDAD" && it.estaActivo && it.tarjeta != null }
        .sortedByDescending { it.emitidoAt ?: "" }

/**
 * Al abrir la app: pide tarjetas y bonos y actualiza el widget. Solo lo hace si la persona
 * tiene el widget puesto, para no hacer dos pedidos de más en cada arranque. Si las
 * tarjetas no cargan (sin red), el widget se queda como estaba.
 */
suspend fun refrescarWidget(context: Context) {
    if (!WidgetTarjeta.instalado(context)) return
    coroutineScope {
        val tarjetas = async { runCatching { ApiClient.service.beneficios().datoOLanzar().data } }
        val bonos = async { runCatching { ApiClient.service.bonos().datoOLanzar().data } }
        val lista = tarjetas.await().getOrNull() ?: return@coroutineScope
        actualizarWidgetBeneficios(context, lista, bonos.await().getOrNull().orEmpty())
    }
}

/** Al cerrar sesión o perderla: el widget vuelve a «Abre Bijao para ver tus sellos». */
fun borrarWidget(context: Context) {
    TarjetaWidgetSnapshot.guardar(context, null)
    WidgetTarjeta.actualizar(context)
}
