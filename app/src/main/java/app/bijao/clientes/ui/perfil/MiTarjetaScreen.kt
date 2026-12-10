package app.bijao.clientes.ui.perfil

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.bijao.clientes.core.models.TarjetaContacto
import app.bijao.clientes.core.models.TarjetaUpdateInput
import app.bijao.clientes.core.network.ApiClient
import app.bijao.clientes.core.network.datoOLanzar
import app.bijao.clientes.core.ui.FotoPerfil
import app.bijao.clientes.ui.beneficios.generarBitmapQR
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Los campos del formulario, con los vacíos como cadena vacía (`aValores` en la web). */
private data class Valores(
    val handle: String = "", val nombre: String = "", val cargo: String = "", val empresa: String = "",
    val empresaUrl: String = "", val bio: String = "", val whatsapp: String = "", val email: String = "",
    val web: String = "", val linkedin: String = "", val instagram: String = "", val activa: Boolean = true,
) {
    constructor(t: TarjetaContacto) : this(
        t.handle, t.nombre.orEmpty(), t.cargo.orEmpty(), t.empresa.orEmpty(), t.empresaUrl.orEmpty(), t.bio.orEmpty(),
        t.whatsappLegible.orEmpty(), t.email.orEmpty(), t.web.orEmpty(), t.linkedin.orEmpty(), t.instagram.orEmpty(), t.activa,
    )

    /** Solo lo que cambió (`cambiosTarjeta` en la web). */
    fun cambios(i: Valores): TarjetaUpdateInput {
        fun si(a: String, b: String) = if (a == b) null else a
        return TarjetaUpdateInput(
            handle = si(handle, i.handle), nombre = si(nombre, i.nombre), cargo = si(cargo, i.cargo),
            empresa = si(empresa, i.empresa), empresaUrl = si(empresaUrl, i.empresaUrl), bio = si(bio, i.bio),
            whatsapp = si(whatsapp, i.whatsapp), email = si(email, i.email), web = si(web, i.web),
            linkedin = si(linkedin, i.linkedin), instagram = si(instagram, i.instagram),
            activa = if (activa == i.activa) null else activa,
        )
    }

    /** Lo que muestra la vista previa mientras se escribe, sin esperar a guardar (`aPrevia`
     * en la web): WhatsApp normalizado, enlaces con `https://` y los vacíos fuera. */
    fun aPrevia(guardada: TarjetaContacto): TarjetaContacto {
        fun texto(s: String) = s.trim().ifEmpty { null }
        val wa = whatsappDigitos(whatsapp)
        return guardada.copy(
            handle = handle, nombre = texto(nombre), cargo = texto(cargo), empresa = texto(empresa),
            empresaUrl = urlPrevia(empresaUrl), bio = texto(bio), whatsapp = wa, whatsappLegible = whatsappLegible(wa),
            email = texto(email), web = urlPrevia(web), linkedin = urlPrevia(linkedin), instagram = urlPrevia(instagram),
            activa = activa,
        )
    }
}

/**
 * Mi tarjeta (Bijao Enlaces): la tarjeta profesional de la persona en `bijao.app/p/<handle>`,
 * con su QR para compartirla. Gemela de `/perfil/tarjeta` en la web y de `MiTarjetaView` en
 * iOS (F3 de `MDs/plan_apps_sincronia_web_dic2026.md`), mismos campos y textos.
 *
 * Nace sola la primera vez que se abre, con el @ como dirección y sin publicar el celular ni
 * el correo: eso lo escribe la persona. La foto es la del perfil.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MiTarjetaScreen(onAtras: () -> Unit) {
    val scope = rememberCoroutineScope()
    var guardada by remember { mutableStateOf<TarjetaContacto?>(null) }
    var inicial by remember { mutableStateOf(Valores()) }
    var v by remember { mutableStateOf(Valores()) }
    var error by remember { mutableStateOf<String?>(null) }
    var errorGuardar by remember { mutableStateOf<String?>(null) }
    var aviso by remember { mutableStateOf<String?>(null) }
    var guardando by remember { mutableStateOf(false) }
    var verPrevia by rememberSaveable { mutableStateOf(false) }

    suspend fun cargar() {
        error = null
        try {
            val t = ApiClient.service.miTarjeta().datoOLanzar()
            guardada = t
            inicial = Valores(t)
            v = inicial
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            error = e.message ?: "No pudimos cargar tu tarjeta."
        }
    }
    LaunchedEffect(Unit) { cargar() }
    LaunchedEffect(aviso) { if (aviso != null) { delay(3000); aviso = null } }

    val sucio = guardada != null && v != inicial

    fun guardar() {
        scope.launch {
            guardando = true
            errorGuardar = null
            try {
                val t = ApiClient.service.guardarMiTarjeta(v.cambios(inicial)).datoOLanzar()
                guardada = t
                inicial = Valores(t)
                v = inicial
                aviso = "Tarjeta guardada"
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                errorGuardar = e.message ?: "No se pudo guardar."
            } finally {
                guardando = false
            }
        }
    }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Mi tarjeta") },
            navigationIcon = { IconButton(onClick = onAtras) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver") } },
            actions = {
                if (sucio) {
                    TextButton(onClick = { v = inicial; errorGuardar = null }, enabled = !guardando) { Text("Descartar") }
                    if (guardando) CircularProgressIndicator(Modifier.padding(horizontal = 16.dp).size(20.dp), strokeWidth = 2.dp)
                    else TextButton(onClick = { guardar() }) { Text("Guardar", fontWeight = FontWeight.SemiBold) }
                }
            },
        )
    }) { padding ->
        val t = guardada
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                t != null -> Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    BloqueQr(t)
                    (errorGuardar ?: aviso)?.let {
                        Text(it, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall,
                            color = if (errorGuardar != null) MaterialTheme.colorScheme.error else Color(0xFF00A344))
                    }

                    // Cómo queda en bijao.app/p/<handle> con lo escrito, aunque no se haya
                    // guardado. «Abrir» del QR sigue mostrando la publicada.
                    Row(
                        Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable(onClickLabel = if (verPrevia) "Ocultar la vista previa" else "Mostrar la vista previa") { verPrevia = !verPrevia }
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Ver cómo se ve", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp).rotate(if (verPrevia) 180f else 0f))
                    }
                    if (verPrevia) {
                        Box(Modifier.fillMaxWidth().padding(top = 4.dp), contentAlignment = Alignment.Center) {
                            MarcoTelefono { VistaTarjeta(v.aPrevia(t)) }
                        }
                    }

                    Titulo("Tu enlace")
                    Campo("Dirección de tu tarjeta", v.handle, { v = v.copy(handle = it.take(40)) },
                        prefijo = "bijao.app/p/", minusculas = true,
                        ayuda = "Letras, números y guiones. Si la cambias, el QR anterior deja de funcionar.")

                    Titulo("Quién eres")
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        FotoPerfil(t.fotoUrl, v.nombre, tamano = 44.dp)
                        Text("Tu tarjeta usa la foto de tu perfil. Cámbiala en Perfil → Editar.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 12.dp))
                    }
                    Campo("Nombre", v.nombre, { v = v.copy(nombre = it.take(80)) })
                    Campo("Cargo", v.cargo, { v = v.copy(cargo = it.take(80)) }, ejemplo = "Ej: Gerente comercial")
                    Campo("Empresa", v.empresa, { v = v.copy(empresa = it.take(80)) })
                    Campo("Enlace de la empresa", v.empresaUrl, { v = v.copy(empresaUrl = it) }, ejemplo = "empresa.com",
                        teclado = KeyboardType.Uri)
                    Campo("Sobre ti", v.bio, { v = v.copy(bio = it.take(160)) }, ejemplo = "Una línea sobre lo que haces.",
                        ayuda = "${v.bio.length}/160", lineas = 2)

                    Titulo("Cómo contactarte")
                    Text("Solo se publica lo que escribas aquí.", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Campo("WhatsApp", v.whatsapp, { v = v.copy(whatsapp = it) }, ejemplo = "300 123 4567",
                        teclado = KeyboardType.Phone, ayuda = "Se usa también para «Llamar».")
                    Campo("Correo", v.email, { v = v.copy(email = it) }, ejemplo = "tu@empresa.com", teclado = KeyboardType.Email)
                    Campo("Sitio web", v.web, { v = v.copy(web = it) }, ejemplo = "tuempresa.com", teclado = KeyboardType.Uri)
                    Campo("LinkedIn", v.linkedin, { v = v.copy(linkedin = it) }, ejemplo = "linkedin.com/in/tu-perfil", teclado = KeyboardType.Uri)
                    Campo("Instagram", v.instagram, { v = v.copy(instagram = it) }, ejemplo = "instagram.com/tu-usuario", teclado = KeyboardType.Uri)

                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Tarjeta publicada", fontWeight = FontWeight.SemiBold)
                            Text("Si la apagas, el enlace y el QR dejan de mostrarla.", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = v.activa, onCheckedChange = { v = v.copy(activa = it) })
                    }
                    Spacer(Modifier.padding(bottom = 24.dp))
                }
                error != null -> Column(Modifier.align(Alignment.Center).padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(error.orEmpty(), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                    TextButton(onClick = { scope.launch { cargar() } }) { Text("Reintentar") }
                }
                else -> CircularProgressIndicator(Modifier.align(Alignment.Center))
            }
        }
    }
}

/** El enlace y su QR, listos para compartir (`QrEnlace` en la web), con el dibujo de Bijao. */
@Composable
private fun BloqueQr(t: TarjetaContacto) {
    val context = LocalContext.current
    val portapapeles = LocalClipboardManager.current
    var copiado by remember(t.handle) { mutableStateOf(false) }
    var qr by remember(t.url) { mutableStateOf<android.graphics.Bitmap?>(null) }
    LaunchedEffect(t.url) { qr = withContext(Dispatchers.Default) { generarBitmapQR(context, t.url, 600) } }
    val visible = "bijao.app/p/${t.handle}"

    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(vertical = 20.dp, horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(192.dp).clip(RoundedCornerShape(20.dp)).background(Color.White).padding(8.dp).alpha(if (t.activa) 1f else 0.4f),
            contentAlignment = Alignment.Center) {
            val b = qr
            if (b != null) Image(b.asImageBitmap(), contentDescription = "Código QR de $visible", modifier = Modifier.fillMaxSize())
            else CircularProgressIndicator()
        }
        if (!t.activa) {
            Text("Apagado: quien lo escanee verá que no está disponible.", style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold, color = Color(0xFFB45309), textAlign = TextAlign.Center)
        }
        Text(visible, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                val envio = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, t.url)
                context.startActivity(Intent.createChooser(envio, "Compartir mi tarjeta"))
            }) {
                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Text("Compartir", modifier = Modifier.padding(start = 6.dp))
            }
            FilledTonalButton(onClick = { portapapeles.setText(AnnotatedString(t.url)); copiado = true }) {
                Icon(if (copiado) Icons.Filled.Check else Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(if (copiado) "Copiado" else "Copiar", modifier = Modifier.padding(start = 6.dp))
            }
            FilledTonalButton(onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(t.url))) }) {
                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Abrir", modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun Titulo(texto: String) {
    Text(texto.uppercase(), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp))
}

@Composable
private fun Campo(
    etiqueta: String, valor: String, onCambio: (String) -> Unit,
    ejemplo: String? = null, ayuda: String? = null, prefijo: String? = null,
    teclado: KeyboardType = KeyboardType.Text, minusculas: Boolean = false, lineas: Int = 1,
) {
    OutlinedTextField(
        value = valor, onValueChange = onCambio,
        label = { Text(etiqueta) },
        placeholder = ejemplo?.let { { Text(it) } },
        prefix = prefijo?.let { { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) } },
        supportingText = ayuda?.let { { Text(it) } },
        singleLine = lineas == 1, minLines = lineas,
        keyboardOptions = KeyboardOptions(
            keyboardType = teclado,
            capitalization = if (minusculas || teclado != KeyboardType.Text) KeyboardCapitalization.None else KeyboardCapitalization.Sentences,
            autoCorrectEnabled = !minusculas && teclado == KeyboardType.Text,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}
