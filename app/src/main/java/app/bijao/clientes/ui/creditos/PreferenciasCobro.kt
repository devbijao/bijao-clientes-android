package app.bijao.clientes.ui.creditos

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.bijao.clientes.core.models.PreferenciaCobro
import app.bijao.clientes.core.models.PreferenciaCobroInput
import app.bijao.clientes.core.network.ApiClient
import app.bijao.clientes.core.network.datoOLanzar
import kotlinx.coroutines.CancellationException

private val NOMBRE = mapOf("APP" to "En esta app", "EMAIL" to "Por correo", "SMS" to "Por SMS")
private val ORDEN = listOf("APP", "EMAIL", "SMS")

/**
 * Lo de «Cómo te avisamos», guardado en Mis créditos y no dentro de la sección.
 * Antes la sección cargaba sola al aparecer, y como vive en un ítem de la lista se
 * destruía al pasar a «Pagados» (o al salir de la pantalla con el scroll): al volver se
 * pedía de nuevo y aparecía tarde, abajo. Ahora lo pide Mis créditos cada vez que está
 * en «Activos» y después de verificar el celular, y se conserva lo último que llegó: al
 * volver se ve al instante y se refresca. Mismo criterio que ios#46.
 */
@Stable
class EstadoPreferenciasCobro {
    var filas by mutableStateOf<List<PreferenciaCobro>?>(null)
        private set
    var canalesConEnvio by mutableStateOf(listOf("APP"))
        private set
    var trabajando by mutableStateOf<String?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    suspend fun cargar() {
        try {
            val r = ApiClient.service.preferenciasCobro().datoOLanzar()
            filas = r.data
            canalesConEnvio = r.canalesConEnvio
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            // Si falla, se queda lo que ya había; sin nada, la sección no se pinta.
            if (filas == null) filas = emptyList()
        }
    }

    suspend fun guardar(f: PreferenciaCobro, canales: List<String>, noContactar: Boolean) {
        trabajando = f.negocio.id
        error = null
        try {
            val r = ApiClient.service.guardarPreferenciaCobro(f.negocio.id, PreferenciaCobroInput(canales, noContactar)).datoOLanzar()
            filas = filas?.map { if (it.negocio.id == f.negocio.id) r.data else it }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            error = "No pudimos guardar el cambio."
        } finally {
            trabajando = null
        }
    }
}

/**
 * "Cómo te avisamos": la persona decide por qué canales cada negocio puede
 * recordarle sus pagos (app, correo, SMS), o pide no ser contactada.
 * Contrapeso de los recordatorios (Ley 2300 de 2023, Art. 2): lo que elige
 * aquí manda sobre lo que el negocio haya declarado. Espejo de
 * `PreferenciasCobro.tsx`. Si la lista llega vacía no se pinta nada.
 *
 * [onGuardar] lo lanza Mis créditos en su propio alcance, para que un guardado no se
 * corte si la sección sale de pantalla.
 */
@Composable
fun PreferenciasCobro(
    estado: EstadoPreferenciasCobro,
    onGuardar: (PreferenciaCobro, List<String>, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val lista = estado.filas
    if (lista.isNullOrEmpty()) return

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(" Cómo te avisamos", style = MaterialTheme.typography.titleSmall)
        }
        Text(
            "Cada negocio puede recordarte tus pagos, solo de lunes a sábado en horario diurno y como máximo una vez al día. Tú eliges por dónde.",
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Column {
                lista.forEach { f ->
                    FilaPreferencia(
                        f = f, canalesConEnvio = estado.canalesConEnvio, ocupado = estado.trabajando == f.negocio.id,
                        onGuardar = { canales, noContactar -> onGuardar(f, canales, noContactar) },
                    )
                }
            }
        }
        estado.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall) }
    }
}

@Composable
private fun FilaPreferencia(
    f: PreferenciaCobro,
    canalesConEnvio: List<String>,
    ocupado: Boolean,
    onGuardar: (List<String>, Boolean) -> Unit,
) {
    val nombreNegocio = f.negocio.nombre ?: "Negocio"
    val activos = ORDEN.filter { f.canales.contains(it) }

    Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(nombreNegocio, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            if (ocupado) CircularProgressIndicator(modifier = Modifier.size(16.dp))
        }
        Text(
            when {
                f.noContactar == "NEGOCIO" -> "Este negocio decidió no enviarte avisos."
                f.noContactar != null -> "Pediste no recibir avisos."
                activos.isEmpty() -> "No recibirás avisos de pago."
                else -> "Te recordaremos tus pagos por los canales que elegiste."
            },
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (f.noContactar == null) {
            ORDEN.filter { canalesConEnvio.contains(it) }.forEach { canal ->
                val on = f.canales.contains(canal)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(NOMBRE[canal] ?: canal, style = MaterialTheme.typography.bodySmall)
                    Switch(
                        checked = on,
                        onCheckedChange = { nuevo -> onGuardar(if (nuevo) f.canales + canal else f.canales - canal, false) },
                        enabled = !ocupado,
                    )
                }
            }
        }

        if (f.noContactar == "CLIENTE_APP") {
            TextButton(onClick = { onGuardar(listOf("APP"), false) }, enabled = !ocupado) { Text("Volver a recibir avisos") }
        }
        if (f.noContactar == null) {
            TextButton(onClick = { onGuardar(emptyList(), true) }, enabled = !ocupado) {
                Text("No quiero que este negocio me contacte", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
