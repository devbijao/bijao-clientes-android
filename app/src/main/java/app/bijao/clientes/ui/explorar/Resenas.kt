package app.bijao.clientes.ui.explorar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.bijao.clientes.core.models.DejarResenaInput
import app.bijao.clientes.core.models.Resena
import app.bijao.clientes.core.models.ResenasResponse
import app.bijao.clientes.core.network.ApiClient
import app.bijao.clientes.core.network.ApiException
import app.bijao.clientes.core.network.datoOLanzar
import app.bijao.clientes.core.pdf.formatearFecha
import app.bijao.clientes.core.pdf.parsearISO
import app.bijao.clientes.core.ui.Estrellas
import app.bijao.clientes.ui.reportar.ObjetoReporte
import app.bijao.clientes.ui.reportar.ReportarSheet
import coil.compose.AsyncImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Solo el total: promedio, estrellas y "(n reseñas)", más el botón para ver
 * el listado completo -- las reseñas individuales ya no se adelantan acá
 * (quedaron solo en [TodasResenasScreen]). Equivalente de `ResumenResenas.swift`. */
@Composable
fun ResumenResenas(respuesta: ResenasResponse, onVerTodas: () -> Unit) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Reseñas", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.padding(top = 8.dp))

            if (respuesta.conteo == 0) {
                Text(
                    "Todavía no hay reseñas.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(
                    respuesta.promedio?.let { "%.1f".format(it) } ?: "—",
                    style = MaterialTheme.typography.headlineMedium,
                )
                Estrellas(valor = respuesta.promedio ?: 0.0)
                Text(
                    "(${respuesta.conteo} reseña${if (respuesta.conteo == 1) "" else "s"})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.padding(top = 10.dp))
                androidx.compose.material3.OutlinedButton(onClick = onVerTodas) { Text("Ver todas") }
            }
        }
    }
}

@Composable
fun ResenaCard(resena: Resena, onReportar: (() -> Unit)? = null) {
    var expandido by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
            AsyncImage(
                model = resena.avatarUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(38.dp).clip(CircleShape),
            )
            Spacer(Modifier.padding(start = 10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(resena.autor, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                    if (resena.esMia) {
                        Text(
                            "Tú",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.padding(start = 8.dp))
                    }
                    Estrellas(valor = resena.calificacion.toDouble(), tamano = 12.dp)
                    // «Reportar» en las reseñas ajenas (Apple guideline 1.2).
                    if (onReportar != null && !resena.esMia) {
                        Box {
                            IconButton(onClick = { menu = true }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Filled.MoreVert, contentDescription = "Más opciones de la reseña",
                                    modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                DropdownMenuItem(text = { Text("Reportar reseña") }, onClick = { menu = false; onReportar() })
                            }
                        }
                    }
                }
                resena.createdAt?.let { fecha ->
                    parsearISO(fecha)?.let {
                        Text(formatearFecha(it), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                resena.comentario?.takeIf { it.isNotBlank() }?.let { comentario ->
                    Spacer(Modifier.padding(top = 6.dp))
                    // Un corte arbitrario de caracteres es más barato que medir
                    // líneas reales, y alcanza: la idea es solo evitar que una
                    // reseña larga empuje el resto de la lista, no ser exacto.
                    val esLarga = comentario.length > 160
                    Text(
                        if (esLarga && !expandido) comentario.take(160).trimEnd() + "…" else comentario,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (esLarga) {
                        Text(
                            if (expandido) "ver menos" else "ver más...",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(top = 4.dp)
                                .clickable { expandido = !expandido },
                        )
                    }
                }
                resena.respuesta?.let {
                    Spacer(Modifier.padding(top = 8.dp))
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            Icons.AutoMirrored.Filled.Reply,
                            contentDescription = null,
                            modifier = Modifier.size(12.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.padding(start = 4.dp))
                        Text(
                            it,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Tu opinión de un negocio: escribirla, editarla (viene prellenada) o borrarla.
 * Espejo de `_componentes/Resenas.tsx` y de su gemelo en iOS; contrato
 * `GET/PUT/DELETE /api/app/negocios/{id}/resenas`.
 *
 * Solo opina quien compró ahí, y eso lo decide el backend (`puede_resenar`; el
 * PUT responde 403 sin compra). Con `mi_resena` se edita o se borra; borrar
 * siempre se puede.
 *
 * @param onCambio recarga las reseñas después de publicar o borrar; no lanza.
 */
@Composable
fun MiOpinion(negocioId: String, resenas: ResenasResponse, onCambio: suspend () -> Unit) {
    val mia = resenas.miResena
    // Saveable para no perder lo escrito si la fila sale de pantalla al subir el
    // teclado. Con `mia` como llave: al publicar o borrar, el formulario toma lo
    // que quedó guardado.
    var escribiendo by rememberSaveable { mutableStateOf(false) }
    var nota by rememberSaveable(mia) { mutableIntStateOf(mia?.calificacion ?: 0) }
    var texto by rememberSaveable(mia) { mutableStateOf(mia?.comentario.orEmpty()) }
    var guardando by remember { mutableStateOf(false) }
    var borrando by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun publicar() {
        if (nota < 1) return
        guardando = true
        error = null
        scope.launch {
            try {
                ApiClient.service.dejarResena(negocioId, DejarResenaInput(nota, texto.trim().ifEmpty { null })).datoOLanzar()
                escribiendo = false
                onCambio()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                // Lo escrito se conserva para reintentar. El 403 sin compra trae su `detail`.
                error = (e as? ApiException)?.message ?: "No pudimos guardar tu opinión"
            } finally {
                guardando = false
            }
        }
    }

    fun borrar() {
        borrando = true
        error = null
        scope.launch {
            try {
                ApiClient.service.borrarResena(negocioId).datoOLanzar()
                nota = 0
                texto = ""
                escribiendo = false
                onCambio()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                error = (e as? ApiException)?.message ?: "No pudimos eliminar tu opinión"
            } finally {
                borrando = false
            }
        }
    }

    when {
        escribiendo -> Column(
            Modifier.fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                .padding(16.dp),
        ) {
            Text("Tu calificación", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Row(Modifier.padding(top = 4.dp)) {
                for (i in 1..5) {
                    IconButton(onClick = { nota = i }, modifier = Modifier.size(40.dp)) {
                        Icon(
                            if (i <= nota) Icons.Filled.Star else Icons.Filled.StarBorder,
                            contentDescription = "$i estrella${if (i == 1) "" else "s"}",
                            tint = Color(0xFFFFC107),
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
            }
            OutlinedTextField(
                value = texto,
                onValueChange = { texto = it.take(MAX_COMENTARIO) },
                placeholder = { Text("¿Cómo te fue? (opcional)") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
            error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 8.dp))
            }
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    // Cancelar descarta lo editado, como en iOS: al volver a abrir sale lo guardado.
                    onClick = {
                        escribiendo = false
                        error = null
                        nota = mia?.calificacion ?: 0
                        texto = mia?.comentario.orEmpty()
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(44.dp),
                ) { Text("Cancelar") }
                Button(
                    onClick = ::publicar,
                    enabled = nota >= 1 && !guardando,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(44.dp),
                ) {
                    if (guardando) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = LocalContentColor.current)
                        Spacer(Modifier.width(8.dp))
                    }
                    Text("Publicar", fontWeight = FontWeight.Bold)
                }
            }
            if (mia != null) {
                TextButton(
                    onClick = ::borrar,
                    enabled = !guardando && !borrando,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                ) {
                    if (borrando) CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp, color = LocalContentColor.current)
                    else Icon(Icons.Outlined.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (borrando) "Eliminando…" else "Eliminar mi opinión", fontSize = 13.sp)
                }
            }
        }

        resenas.puedeResenar || mia != null -> OutlinedButton(
            onClick = { escribiendo = true },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
            Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text(if (mia != null) "Editar mi opinión" else "Escribir una opinión", fontWeight = FontWeight.SemiBold)
        }

        // Se explica por qué no puede opinar: un botón ausente sin motivo se lee como un fallo.
        else -> Text(
            "Podrás opinar cuando compres aquí. Así las opiniones son de gente que de verdad vino.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        )
    }
}

private const val MAX_COMENTARIO = 1000

/** "Ver todas" desde la ficha -- arranca con lo ya cargado ahí para no
 * mostrar un spinner de entrada. Equivalente de `TodasResenasView.swift`. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun TodasResenasScreen(negocioId: String, resumenInicial: ResenasResponse, onAtras: () -> Unit) {
    var respuesta by remember { mutableStateOf(resumenInicial) }
    var reportando by remember { mutableStateOf<Resena?>(null) }

    LaunchedEffect(negocioId) {
        try {
            respuesta = ApiClient.service.resenas(negocioId).datoOLanzar()
        } catch (e: Exception) {
            // Se queda con el resumen inicial si el refetch falla.
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Reseñas") },
                navigationIcon = {
                    IconButton(onClick = onAtras) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Atrás")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxWidth().padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        respuesta.promedio?.let { "%.1f".format(it) } ?: "—",
                        style = MaterialTheme.typography.headlineLarge,
                    )
                    Estrellas(valor = respuesta.promedio ?: 0.0)
                    Text(
                        "${respuesta.conteo} reseña${if (respuesta.conteo == 1) "" else "s"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(respuesta.data) { resena ->
                ResenaCard(resena, onReportar = resena.ref?.let { { reportando = resena } })
            }
        }
    }
    reportando?.let { r ->
        ReportarSheet(ObjetoReporte.Resena(negocioId, r.ref.orEmpty()), "Reportar reseña") { reportando = null }
    }
}
