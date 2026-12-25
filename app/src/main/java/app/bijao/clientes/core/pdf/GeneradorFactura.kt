package app.bijao.clientes.core.pdf

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import app.bijao.clientes.core.models.CompraDetalle
import java.io.File
import java.io.FileOutputStream
import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Genera el PDF de una factura a partir de los mismos datos que ya muestra
 * `CompraDetalleScreen`. No existe un endpoint de PDF en el backend -- las
 * facturas del CRM se generan con jsPDF en el navegador, algo que no aplica
 * a una app nativa -- así que se arma acá con `PdfDocument` (equivalente
 * directo de `UIGraphicsPDFRenderer` en iOS), sin depender de la red.
 */
private const val ANCHO_CARTA = 612
private const val ALTO_CARTA = 792
private const val MARGEN = 48f
private val AZUL_BIJAO = Color.rgb(0, 123, 255)

fun generarFacturaPDF(detalle: CompraDetalle): ByteArray {
    val documento = PdfDocument()
    val pagina = documento.startPage(PdfDocument.PageInfo.Builder(ANCHO_CARTA, ALTO_CARTA, 1).create())
    val canvas = pagina.canvas
    var y = MARGEN

    val paintNormal = Paint().apply { textSize = 12f; color = Color.BLACK; isAntiAlias = true }
    val paintNegrita = Paint(paintNormal).apply { typeface = Typeface.DEFAULT_BOLD }
    val paintTitulo = Paint().apply { textSize = 24f; color = AZUL_BIJAO; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
    val paintSubtitulo = Paint().apply { textSize = 16f; color = Color.BLACK; isAntiAlias = true }
    val paintSeccion = Paint(paintNegrita).apply { textSize = 14f }
    val paintTotal = Paint().apply { textSize = 16f; color = AZUL_BIJAO; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
    val paintIncluye = Paint().apply { textSize = 10f; color = Color.rgb(110, 110, 115); isAntiAlias = true }

    fun escribir(texto: String, paint: Paint, salto: Float) {
        canvas.drawText(texto, MARGEN, y, paint)
        y += salto
    }

    escribir("Bijao", paintTitulo, 34f)
    escribir(detalle.negocio ?: "Negocio", paintSubtitulo, 30f)

    detalle.numeroFactura?.let { escribir("Factura: $it", paintNormal, 18f) }
    detalle.fecha?.let { fecha ->
        parsearISO(fecha)?.let { escribir("Fecha: ${formatearFecha(it)}", paintNormal, 18f) }
    }
    y += 20f

    escribir("Productos", paintSeccion, 24f)
    detalle.items.forEach { item ->
        val nombre = item.nombre ?: "Producto"
        val linea = "$nombre  —  ${"%.0f".format(item.cantidad)} × ${formatoCOP(item.precioUnitario)}"
        val incluye = item.adicionales?.incluye
        if (incluye == null) {
            escribir(linea, paintNormal, 20f)
        } else {
            // «Arma tu precio» (C1): «Incluye: …» debajo del producto, cortado por palabras.
            escribir(linea, paintNormal, 15f)
            // Espacios duros para que «2 × Perla» no se parta y el « · » quede al final del renglón.
            val texto = "Incluye: " + incluye.replace(" × ", "\u00A0×\u00A0").replace(" · ", "\u00A0· ")
            renglones(texto, paintIncluye, ANCHO_CARTA - 2 * MARGEN - SANGRIA).forEach { renglon ->
                canvas.drawText(renglon, MARGEN + SANGRIA, y, paintIncluye)
                y += 13f
            }
            y += 7f
        }
    }
    y += 16f

    escribir("Subtotal: ${formatoCOP(detalle.subtotal)}", paintNormal, 18f)
    if (detalle.descuento > 0) {
        escribir("Descuento: -${formatoCOP(detalle.descuento)}", paintNormal, 18f)
    }
    y += 8f
    escribir("Total: ${formatoCOP(detalle.total)}", paintTotal, 0f)

    documento.finishPage(pagina)
    val salida = java.io.ByteArrayOutputStream()
    documento.writeTo(salida)
    documento.close()
    return salida.toByteArray()
}

private const val SANGRIA = 12f

/** Corta [texto] por palabras para que cada renglón quepa en [ancho] puntos. */
private fun renglones(texto: String, paint: Paint, ancho: Float): List<String> {
    val salida = mutableListOf<String>()
    var actual = ""
    for (palabra in texto.split(' ')) {
        val prueba = if (actual.isEmpty()) palabra else "$actual $palabra"
        if (actual.isNotEmpty() && paint.measureText(prueba) > ancho) {
            salida += actual
            actual = palabra
        } else {
            actual = prueba
        }
    }
    if (actual.isNotEmpty()) salida += actual
    return salida
}

private fun formatoCOP(valor: Double): String =
    NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-CO")).apply { maximumFractionDigits = 0 }.format(valor)

/** Postgres manda `fecha_emision` con o sin fracción de segundo según la fila
 * -- `Instant.parse` de Java ya tolera ambos formatos sin necesitar dos
 * parsers distintos como en iOS. */
fun parsearISO(texto: String): Instant? = try {
    Instant.parse(texto)
} catch (e: Exception) {
    null
}

fun formatearFecha(instante: Instant): String =
    DateTimeFormatter.ofPattern("d MMM yyyy", Locale.forLanguageTag("es-CO"))
        .withZone(ZoneId.systemDefault())
        .format(instante)

/** Genera el PDF y lo deja en el caché -- tanto abrirlo con un visor externo
 * como compartirlo necesitan un archivo accesible por `content://` (vía
 * `FileProvider`), no los bytes en memoria. */
fun generarYGuardarFacturaPDF(context: Context, detalle: CompraDetalle): File? {
    return try {
        val datos = generarFacturaPDF(detalle)
        val carpeta = File(context.cacheDir, "facturas").apply { mkdirs() }
        val archivo = File(carpeta, "Factura-${detalle.numeroFactura ?: detalle.id}.pdf")
        FileOutputStream(archivo).use { it.write(datos) }
        archivo
    } catch (e: Exception) {
        null
    }
}
