package app.bijao.clientes.ui.perfil

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.bijao.clientes.core.models.TarjetaContacto
import coil.compose.AsyncImage

// Colores de la página pública (`--brand`, `--brand-soft` y la escala neutral de Tailwind).
private val Marca = Color(0xFF007BFF)
private val MarcaSuave = Color(0xFFE6F1FF)
private val Fondo = Color(0xFFEEF0F3)
private val Gris100 = Color(0xFFF5F5F5)
private val Gris300 = Color(0xFFD4D4D4)
private val Gris400 = Color(0xFFA3A3A3)
private val Gris500 = Color(0xFF737373)
private val Gris700 = Color(0xFF404040)
private val Gris900 = Color(0xFF171717)

/** Alto de la pantalla del marco, como `MarcoTelefono.tsx` (320 × 600). */
private val ALTO_PANTALLA = 600.dp

// ── Normalización: la misma de `aPrevia` y `enlaces-publico.ts` en la web ──────────────

/** Dígitos para wa.me y tel: un celular colombiano de 10 dígitos recibe el 57. */
internal fun whatsappDigitos(texto: String?): String? {
    val d = texto.orEmpty().filter { it in '0'..'9' }
    if (d.isEmpty()) return null
    return if (d.length == 10 && d.startsWith("3")) "57$d" else d
}

/** «+57 300 123 4567» para mostrar; otros indicativos van tal cual con el «+». */
internal fun whatsappLegible(digitos: String?): String? {
    val d = digitos.orEmpty().filter { it in '0'..'9' }
    if (d.isEmpty()) return null
    if (d.length == 10 && d.startsWith("3")) return "+57 ${d.substring(0, 3)} ${d.substring(3, 6)} ${d.substring(6)}"
    if (d.startsWith("57") && d.length == 12) return "+57 ${d.substring(2, 5)} ${d.substring(5, 8)} ${d.substring(8)}"
    return "+$d"
}

/** Lo que se escribió como enlace, con `https://` si no lo trae; vacío = no se publica. */
internal fun urlPrevia(s: String): String? {
    val t = s.trim()
    if (t.isEmpty()) return null
    return if (Regex("^https?://", RegexOption.IGNORE_CASE).containsMatchIn(t)) t else "https://$t"
}

/** En las filas el enlace se lee sin esquema ni `www.`: «linkedin.com/in/ana». */
private fun sinEsquema(url: String) = url.replace(Regex("^https?://(www\\.)?"), "").removeSuffix("/")

/** Iniciales para cuando no hay foto ni logo: «Barbería Tres Hojas» → «BT». */
private fun iniciales(nombre: String?): String {
    val partes = nombre.orEmpty().trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    return ((partes.getOrNull(0)?.take(1) ?: "") + (partes.getOrNull(1)?.take(1) ?: "")).uppercase().ifEmpty { "B" }
}

// ── Íconos de marca: los trazos de lucide 0.576 que usa la web (`components/iconos/marcas.ts`) ──

private fun iconoDeTrazos(nombre: String, vararg trazos: String): ImageVector =
    ImageVector.Builder(nombre, 24.dp, 24.dp, 24f, 24f).apply {
        trazos.forEach {
            addPath(
                pathData = addPathNodes(it), stroke = SolidColor(Color.Black), strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            )
        }
    }.build()

private val IconoLinkedin = iconoDeTrazos(
    "linkedin",
    "M16 8a6 6 0 0 1 6 6v7h-4v-7a2 2 0 0 0-2-2 2 2 0 0 0-2 2v7h-4v-7a6 6 0 0 1 6-6z",
    "M2 9h4v12H2z",
    "M2 4a2 2 0 1 0 4 0a2 2 0 1 0-4 0",
)

private val IconoInstagram = iconoDeTrazos(
    "instagram",
    "M7 2h10a5 5 0 0 1 5 5v10a5 5 0 0 1-5 5H7a5 5 0 0 1-5-5V7a5 5 0 0 1 5-5z",
    "M16 11.37A4 4 0 1 1 12.63 8 4 4 0 0 1 16 11.37z",
    "M17.5 6.5h0.01",
)

// ── La tarjeta ────────────────────────────────────────────────────────────────────────

/** Marco de teléfono para la vista previa: lo que se ve aquí es lo que verá quien
 * escanee el QR. El contenido se desplaza dentro del marco, no la pantalla. */
@Composable
fun MarcoTelefono(modifier: Modifier = Modifier, contenido: @Composable () -> Unit) {
    Box(
        modifier.widthIn(max = 320.dp).fillMaxWidth()
            .shadow(16.dp, RoundedCornerShape(40.dp))
            .clip(RoundedCornerShape(40.dp))
            .background(Gris900)
            .padding(8.dp),
    ) {
        Box(Modifier.fillMaxWidth().height(ALTO_PANTALLA).clip(RoundedCornerShape(32.dp)).background(Color.White)) {
            contenido()
            Box(Modifier.align(Alignment.TopCenter).padding(top = 8.dp).size(96.dp, 20.dp).clip(CircleShape).background(Gris900))
        }
    }
}

private data class FilaContacto(val rotulo: String, val valor: String, val icono: ImageVector)

/**
 * La tarjeta profesional tal como queda en `bijao.app/p/<handle>`. Espejo de
 * `VistaTarjeta.tsx` en modo `previa`: sin enlaces, porque es solo para ver cómo
 * queda. Cabecera con foto, cargo y empresa; los datos de contacto en filas; y abajo,
 * al alcance del pulgar, WhatsApp y «Guardar contacto».
 */
@Composable
fun VistaTarjeta(t: TarjetaContacto, modifier: Modifier = Modifier) {
    val filas = buildList {
        t.whatsappLegible?.takeIf { it.isNotBlank() }?.let { add(FilaContacto("Celular", it, Icons.Outlined.Phone)) }
        t.email?.takeIf { it.isNotBlank() }?.let { add(FilaContacto("Correo", it, Icons.Outlined.Email)) }
        t.web?.takeIf { it.isNotBlank() }?.let { add(FilaContacto("Sitio web", sinEsquema(it), Icons.Outlined.Language)) }
        t.linkedin?.takeIf { it.isNotBlank() }?.let { add(FilaContacto("LinkedIn", sinEsquema(it), IconoLinkedin)) }
        t.instagram?.takeIf { it.isNotBlank() }?.let { add(FilaContacto("Instagram", sinEsquema(it), IconoInstagram)) }
    }

    BoxWithConstraints(modifier.fillMaxSize().background(Fondo)) {
        val alto = maxHeight
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
            // Al menos el alto de la pantalla: las acciones bajan a la zona del pulgar.
            Column(
                Modifier.fillMaxWidth().heightIn(min = alto).padding(start = 16.dp, end = 16.dp, top = 36.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Cabecera(t)
                    if (filas.isNotEmpty()) Filas(filas)
                }
                Column(Modifier.padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (!t.whatsapp.isNullOrBlank()) BotonAccion("WhatsApp", Icons.Outlined.ChatBubbleOutline, Marca, Modifier.weight(1f))
                        BotonAccion("Guardar contacto", Icons.Outlined.PersonAdd, Gris900, Modifier.weight(1f))
                    }
                    Text("Hecho con Bijao", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Gris400,
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun Cabecera(t: TarjetaContacto) {
    val forma = RoundedCornerShape(28.dp)
    Column(Modifier.fillMaxWidth().shadow(1.dp, forma).clip(forma).background(Color.White).padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(72.dp).clip(CircleShape).background(MarcaSuave)
                    .border(4.dp, MarcaSuave.copy(alpha = 0.6f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(iniciales(t.nombre), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Marca)
                if (t.fotoUrl != null) {
                    AsyncImage(t.fotoUrl, contentDescription = null, contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().clip(CircleShape))
                }
            }
            Column(Modifier.weight(1f).padding(start = 16.dp)) {
                Text(t.nombre ?: "Tu nombre", fontSize = 20.sp, fontWeight = FontWeight.Bold, lineHeight = 24.sp, color = Gris900)
                t.cargo?.let {
                    Text(it, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Gris500, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
                }
                t.empresa?.let { ChipEmpresa(it, conEnlace = t.empresaUrl != null) }
            }
        }
        t.bio?.let {
            HorizontalDivider(Modifier.padding(top = 16.dp), color = Gris100)
            Text(it, fontSize = 14.sp, lineHeight = 22.sp, color = Gris500, maxLines = 3, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 14.dp))
        }
    }
}

/** Azul y con flecha si la empresa tiene enlace; gris si no. */
@Composable
private fun ChipEmpresa(empresa: String, conEnlace: Boolean) {
    val tinta = if (conEnlace) Marca else Gris700
    Row(
        Modifier.padding(top = 8.dp).clip(CircleShape).background(if (conEnlace) MarcaSuave else Gris100)
            .padding(start = 2.dp, end = 10.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(20.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
            Text(iniciales(empresa), fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Marca)
        }
        Text(empresa, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = tinta, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 6.dp).weight(1f, fill = false))
        if (conEnlace) Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = tinta, modifier = Modifier.padding(start = 2.dp).size(14.dp))
    }
}

@Composable
private fun Filas(filas: List<FilaContacto>) {
    val forma = RoundedCornerShape(28.dp)
    Column(Modifier.fillMaxWidth().shadow(1.dp, forma).clip(forma).background(Color.White)) {
        filas.forEachIndexed { i, f ->
            if (i > 0) HorizontalDivider(color = Gris100)
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(Gris100), contentAlignment = Alignment.Center) {
                    Icon(f.icono, contentDescription = null, tint = Gris500, modifier = Modifier.size(16.dp))
                }
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(f.rotulo.uppercase(), fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = Gris400,
                        letterSpacing = 0.8.sp, lineHeight = 16.sp)
                    Text(f.valor, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Gris900, lineHeight = 20.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = Gris300, modifier = Modifier.size(16.dp))
            }
        }
    }
}

/** En el marco angosto «Guardar contacto» no cabe a 15 sp junto a WhatsApp: el texto se
 * encoge hasta 11 sp y el espacio con el ícono es corto, como se resolvió en iOS. */
@Composable
private fun BotonAccion(texto: String, icono: ImageVector, fondo: Color, modifier: Modifier) {
    Row(
        modifier.height(48.dp).shadow(1.dp, CircleShape).clip(CircleShape).background(fondo).padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icono, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(4.dp))
        BasicText(
            texto,
            style = TextStyle(color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp),
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = 15.sp),
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}
