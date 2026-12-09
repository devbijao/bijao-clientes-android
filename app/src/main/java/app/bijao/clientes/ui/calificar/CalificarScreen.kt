package app.bijao.clientes.ui.calificar

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import app.bijao.clientes.core.models.CalificacionHecha
import app.bijao.clientes.core.models.CalificarInput
import app.bijao.clientes.core.models.CalificarRespuesta
import app.bijao.clientes.core.models.CompraParaCalificar
import app.bijao.clientes.core.models.CompraPorCalificar
import app.bijao.clientes.core.network.ApiClient
import app.bijao.clientes.core.network.ApiException
import app.bijao.clientes.core.network.datoOLanzar
import app.bijao.clientes.core.pdf.parsearISO
import app.bijao.clientes.ui.beneficios.FormatoBonos
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val NOTAS = listOf("", "Mal", "Regular", "Bien", "Muy bien", "Excelente")
private val AMARILLO = Color(0xFFF2B705)

/**
 * «¿Cómo te fue?»: calificar una compra. Gemelo de `/calificar/[id]` en la web
 * (`_componentes/Calificar.tsx`) y de `CalificarView` en iOS, mismos textos.
 * Privada: solo la ve el negocio. Si el negocio lo eligió, responder da 1 sello.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalificarScreen(compraId: String, onAtras: () -> Unit, onVerTarjeta: () -> Unit) {
    val scope = rememberCoroutineScope()
    var compra by remember { mutableStateOf<CompraParaCalificar?>(null) }
    var errorCarga by remember { mutableStateOf<String?>(null) }
    var estrellas by remember { mutableIntStateOf(0) }
    var comentario by remember { mutableStateOf("") }
    var enviando by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var listo by remember { mutableStateOf<CalificarRespuesta?>(null) }

    suspend fun cargar() {
        try {
            compra = ApiClient.service.compraParaCalificar(compraId).datoOLanzar().data
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            errorCarga = e.message ?: "Inténtalo de nuevo en un momento."
        }
    }
    LaunchedEffect(compraId) { cargar() }

    fun enviar() {
        if (estrellas == 0 || enviando) return
        scope.launch {
            enviando = true
            error = null
            try {
                listo = ApiClient.service.calificar(
                    compraId, CalificarInput(estrellas, comentario.trim().ifBlank { null }),
                ).datoOLanzar().data
            } catch (e: ApiException) {
                if (e.estado == 409) cargar()   // ya calificada en otro lado: se muestra como tal
                else error = e.message
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                error = "No pudimos enviar tu calificación. Inténtalo de nuevo."
            } finally {
                enviando = false
            }
        }
    }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text("¿Cómo te fue?") },
            navigationIcon = { IconButton(onClick = onAtras) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver") } },
        )
    }) { padding ->
        val c = compra
        val r = listo
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                c != null && r != null -> Gracias(c, r) { if (r.sello) onVerTarjeta() else onAtras() }
                c != null -> Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text(c.negocio ?: "Negocio", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center)
                    Text(dia(c.fecha), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(resumen(c), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center)
                    val hecha = c.calificacion
                    when {
                        hecha != null -> YaCalificada(hecha, c.negocio)
                        !c.puedeCalificar -> Text("Esta compra ya no se puede calificar.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 24.dp))
                        else -> {
                            SelectorEstrellas(estrellas) { estrellas = it }
                            AnimatedVisibility(visible = estrellas > 0) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(buildAnnotatedString {
                                        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
                                            append(if (estrellas <= 3) "¿Qué podrían mejorar?" else "¿Algo que quieras contarles?")
                                        }
                                        withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)) { append(" (opcional)") }
                                    })
                                    OutlinedTextField(comentario, { if (it.length <= 300) comentario = it },
                                        modifier = Modifier.fillMaxWidth(), minLines = 3, maxLines = 6)
                                }
                            }
                            if (c.conSello) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Verified, contentDescription = null, modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.primary)
                                    Text("Te damos 1 sello por responder, pongas las estrellas que pongas.",
                                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(start = 6.dp))
                                }
                            }
                            error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                            Button(onClick = { enviar() }, enabled = estrellas > 0 && !enviando,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)) {
                                if (enviando) CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                                else Text(if (c.conSello) "Enviar y ganar 1 sello" else "Enviar", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
                errorCarga != null -> Text(errorCarga.orEmpty(), color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center, modifier = Modifier.align(Alignment.Center).padding(32.dp))
                else -> CircularProgressIndicator(Modifier.align(Alignment.Center))
            }
        }
    }
}

@Composable
private fun SelectorEstrellas(valor: Int, onCambio: (Int) -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (1..5).forEach { i ->
                Icon(
                    if (i <= valor) Icons.Filled.Star else Icons.Filled.StarBorder,
                    contentDescription = null,
                    tint = if (i <= valor) AMARILLO else MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(44.dp).clip(CircleShape).clickable { onCambio(i) }
                        .semantics { contentDescription = "$i de 5, ${NOTAS[i]}" },
                )
            }
        }
        Text(if (valor == 0) "Toca una estrella" else NOTAS[valor], color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun YaCalificada(hecha: CalificacionHecha, negocio: String?) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.padding(top = 12.dp)) {
        Row { (1..5).forEach { i ->
            Icon(if (i <= hecha.estrellas) Icons.Filled.Star else Icons.Filled.StarBorder, contentDescription = null,
                tint = if (i <= hecha.estrellas) AMARILLO else MaterialTheme.colorScheme.outline)
        } }
        val respuesta = hecha.respuesta
        if (!respuesta.isNullOrBlank()) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)).padding(14.dp)) {
                Text("${negocio ?: "El negocio"} te respondió", style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary)
                Text(respuesta, modifier = Modifier.padding(top = 4.dp))
            }
        } else {
            Text("Ya calificaste esta compra. ¡Gracias!", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Gracias(c: CompraParaCalificar, r: CalificarRespuesta, onListo: () -> Unit) {
    val negocio = c.negocio ?: "el negocio"
    Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center) {
        Icon(if (r.sello) Icons.Filled.Verified else Icons.Filled.Favorite, contentDescription = null,
            modifier = Modifier.size(56.dp),
            tint = if (r.sello) MaterialTheme.colorScheme.primary else Color(0xFFE91E63))
        Text("¡Gracias!", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 16.dp))
        Text((if (r.sello) "Ganaste 1 sello en $negocio. " else "") + "Tu opinión le llegó a $negocio.",
            textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
        Spacer(Modifier.padding(top = 32.dp))
        Button(onClick = onListo, modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)) {
            Text(if (r.sello) "Ver mi tarjeta" else "Listo", fontWeight = FontWeight.SemiBold)
        }
    }
}

private fun resumen(c: CompraParaCalificar): String {
    val productos = c.productos.filterNotNull().take(3).joinToString(", ")
    val total = FormatoBonos.pesos(c.total)
    return if (productos.isEmpty()) total else "$productos · $total"
}

private fun dia(iso: String): String {
    val fecha = parsearISO(iso) ?: return ""
    return DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", Locale.forLanguageTag("es-CO"))
        .withZone(ZoneId.of("America/Bogota")).format(fecha)
        .replaceFirstChar { it.uppercase() }
}

/** «Cuéntales cómo te fue» en Inicio, debajo del QR: una fila por compra (máx. 3). */
@Composable
fun PorCalificarSeccion(compras: List<CompraPorCalificar>, onCalificar: (String) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Cuéntales cómo te fue", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        compras.forEach { c ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { onCalificar(c.id) }.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(36.dp).clip(CircleShape).background(AMARILLO.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.RateReview, contentDescription = null, tint = AMARILLO, modifier = Modifier.size(20.dp))
                }
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(c.negocio, fontWeight = FontWeight.SemiBold)
                    Text(if (c.conSello) "Responde y gana 1 sello" else "Un toque y listo",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.AutoMirrored.Filled.ArrowForwardIos, contentDescription = null, modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
