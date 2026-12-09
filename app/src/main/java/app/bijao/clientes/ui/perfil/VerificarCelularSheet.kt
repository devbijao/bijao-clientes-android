package app.bijao.clientes.ui.perfil

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.bijao.clientes.core.models.Perfil
import app.bijao.clientes.core.models.PedirCodigoCelularInput
import app.bijao.clientes.core.models.VerificarCelularInput
import app.bijao.clientes.core.network.ApiClient
import app.bijao.clientes.core.network.datoOLanzar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val ESPERA_REENVIO = 60

/**
 * «Verificar mi celular» (F5 de `MDs/plan_apps_sincronia_web_dic2026.md`). Dos pasos:
 * el número y el código de 6 dígitos que llega por SMS. Lo comprueba el backend
 * (`routers/app_celular.py`), que además recupera las fichas unidas a este número sin
 * verificar. Gemelo de `VerificarCelularView` (iOS) y de la hoja de la web, mismos textos.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VerificarCelularSheet(
    celularInicial: String?,
    onListo: (Perfil, Int) -> Unit,
    onCerrar: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val estadoHoja = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var celular by remember { mutableStateOf(celularInicial.orEmpty().filter(Char::isDigit).takeLast(10)) }
    var codigo by remember { mutableStateOf("") }
    var enCodigo by remember { mutableStateOf(false) }
    var cargando by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var espera by remember { mutableIntStateOf(0) }

    LaunchedEffect(espera) {
        if (espera > 0) { delay(1000); espera -= 1 }
    }

    fun enviar() {
        if (celular.length != 10 || cargando) return
        scope.launch {
            cargando = true
            error = null
            try {
                ApiClient.service.pedirCodigoCelular(PedirCodigoCelularInput(celular)).datoOLanzar()
                codigo = ""
                enCodigo = true
                espera = ESPERA_REENVIO
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                error = e.message ?: "No pudimos enviar el código."
            } finally {
                cargando = false
            }
        }
    }

    fun verificar() {
        if (codigo.length != 6 || cargando) return
        scope.launch {
            cargando = true
            error = null
            try {
                val r = ApiClient.service.verificarCelular(VerificarCelularInput(celular, codigo)).datoOLanzar()
                onListo(r.data, r.negociosVinculados ?: 0)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                error = e.message ?: "No pudimos verificar el código."
            } finally {
                cargando = false
            }
        }
    }

    ModalBottomSheet(onDismissRequest = { if (!cargando) onCerrar() }, sheetState = estadoHoja) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 24.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp))
            Text("Verifica tu celular", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            if (!enCodigo) {
                Text(
                    "Te mandamos un código por SMS. Así confirmamos que el número es tuyo y te mostramos tus compras, bonos y créditos en los negocios donde lo usas.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedTextField(
                    value = celular,
                    onValueChange = { celular = it.filter(Char::isDigit).take(10) },
                    placeholder = { Text("300 123 4567") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth(),
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                BotonPrincipal("Enviar código", habilitado = celular.length == 10, cargando = cargando) { enviar() }
            } else {
                Text("Escribe el código de 6 dígitos que te mandamos al $celular.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = { enCodigo = false; error = null }, enabled = !cargando) { Text("Cambiar número") }
                OutlinedTextField(
                    value = codigo,
                    onValueChange = {
                        codigo = it.filter(Char::isDigit).take(6)
                        if (codigo.length == 6) verificar()
                    },
                    placeholder = { Text("······", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = FontFamily.Monospace, textAlign = TextAlign.Center, letterSpacing = 8.sp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth(),
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                BotonPrincipal("Verificar", habilitado = codigo.length == 6, cargando = cargando) { verificar() }
                TextButton(onClick = { enviar() }, enabled = espera == 0 && !cargando, modifier = Modifier.fillMaxWidth()) {
                    Text(if (espera > 0) "Reenviar código en $espera s" else "Reenviar código")
                }
            }
        }
    }
}

@Composable
private fun BotonPrincipal(texto: String, habilitado: Boolean, cargando: Boolean, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = habilitado && !cargando, modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)) {
        if (cargando) CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
        else Text(texto, fontWeight = FontWeight.SemiBold)
    }
}

/**
 * Aviso de Historial, Bonos y Wallet: solo sale si `GET /perfil` trae
 * `vinculos_sin_verificar`. Abre la verificación ahí mismo y avisa para recargar.
 */
@Composable
fun AvisoVerificarCelular(que: String, onVerificado: () -> Unit = {}) {
    var perfil by remember { mutableStateOf<Perfil?>(null) }
    var abierta by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        perfil = try {
            ApiClient.service.perfil().datoOLanzar().data
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            null
        }
    }
    val p = perfil ?: return
    if (p.vinculosSinVerificar != true) return
    Row(
        Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)).clickable { abierta = true }.padding(14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp))
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text("Verifica tu celular para ver $que.", style = MaterialTheme.typography.titleSmall)
            Text("Por seguridad, solo te los mostramos cuando confirmamos que el número es tuyo.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Filled.ArrowForwardIos, contentDescription = null, modifier = Modifier.size(14.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (abierta) {
        VerificarCelularSheet(
            celularInicial = p.celular,
            onListo = { _, _ -> abierta = false; perfil = null; onVerificado() },
            onCerrar = { abierta = false },
        )
    }
}
