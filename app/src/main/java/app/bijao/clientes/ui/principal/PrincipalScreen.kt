package app.bijao.clientes.ui.principal

import android.Manifest
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import app.bijao.clientes.EnlacesEntrantes
import app.bijao.clientes.BijaoClientesApp
import app.bijao.clientes.core.AppConfig
import app.bijao.clientes.core.accesos.AccesosRapidos
import app.bijao.clientes.core.widget.refrescarWidget
import app.bijao.clientes.core.models.Notificacion
import app.bijao.clientes.core.push.AvisosPush
import app.bijao.clientes.core.push.PushAndroid
import app.bijao.clientes.core.seguridad.BloqueoApp
import kotlinx.coroutines.launch
import app.bijao.clientes.ui.beneficios.BeneficiosScreen
import app.bijao.clientes.ui.comunidad.ComunidadScreen
import app.bijao.clientes.ui.comunidad.EventoComunidadScreen
import app.bijao.clientes.ui.beneficios.BonoDetalleScreen
import app.bijao.clientes.ui.beneficios.TarjetaDetalleScreen
import app.bijao.clientes.core.models.Perfil
import app.bijao.clientes.ui.contactos.AjustesContactosScreen
import app.bijao.clientes.ui.contactos.ContactosScreen
import app.bijao.clientes.ui.contactos.PerfilPersonaScreen
import app.bijao.clientes.ui.contactos.SolicitudesScreen
import app.bijao.clientes.ui.perfil.EditarPerfilScreen
import app.bijao.clientes.ui.creditos.CreditoDetalleScreen
import app.bijao.clientes.ui.creditos.CreditosScreen
import app.bijao.clientes.ui.cuentas.DividirScreen
import app.bijao.clientes.ui.cuentas.MisCuentasScreen
import app.bijao.clientes.ui.explorar.ExplorarScreen
import app.bijao.clientes.ui.explorar.NegocioDetalleScreen
import app.bijao.clientes.ui.favoritos.FavoritosScreen
import app.bijao.clientes.ui.historial.CompraDetalleScreen
import app.bijao.clientes.ui.historial.ConsumoDetalleScreen
import app.bijao.clientes.ui.historial.HistorialScreen
import app.bijao.clientes.ui.calificar.CalificarScreen
import app.bijao.clientes.ui.inicio.InicioScreen
import app.bijao.clientes.ui.inicio.NotificacionesScreen
import app.bijao.clientes.ui.perfil.PerfilScreen
import app.bijao.clientes.ui.wallet.WalletScreen

private data class Tab(val ruta: String, val etiqueta: String, val icono: androidx.compose.ui.graphics.vector.ImageVector)

private val TABS = listOf(
    Tab("inicio", "Inicio", Icons.Filled.Home),
    Tab("explorar", "Explorar", Icons.Filled.Explore),
    Tab("beneficios", "Beneficios", Icons.Filled.CardGiftcard),
    Tab("favoritos", "Favoritos", Icons.Filled.Favorite),
    Tab("perfil", "Perfil", Icons.Filled.Person),
)

/**
 * Sombrilla de navegación post-login -- equivalente de `MainTabView` en iOS:
 * mismas cinco pestañas (Inicio, Explorar, Beneficios, Favoritos, Perfil).
 */
@Composable
fun PrincipalScreen(
    perfil: Perfil,
    negociosVinculadosAlRegistrarse: Int = 0,
    onToastVinculadosMostrado: () -> Unit = {},
    onPerfilActualizado: (Perfil) -> Unit,
) {
    val navController = rememberNavController()

    // Una sola forma de cambiar de pestaña, para la barra y para los botones de los
    // estados vacíos («Mostrar mi código», «Explorar negocios»).
    fun irAPestana(ruta: String) {
        if (ruta == "inicio") {
            // «Inicio» es la raíz del grafo. Navegar a ella con restoreState restauraba
            // la pila guardada BAJO la raíz (p. ej. [inicio, perfil]) y volvía a mostrar
            // Perfil: tocar Inicio no llevaba a Inicio. A la raíz se vuelve sacando lo de
            // encima (guardando el estado de esa pestaña).
            navController.popBackStack("inicio", inclusive = false, saveState = true)
        } else {
            navController.navigate(ruta) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val rutaActual = backStackEntry?.destination?.route
    val bordeTabs = MaterialTheme.colorScheme.outline

    // Con el bloqueo con huella, el push, el enlace y el permiso de avisos esperan a que
    // se desbloquee: así nada se abre encima del bloqueo (una hoja, CeremoniaPremio en
    // Beneficios, el navegador).
    val bloqueada by BloqueoApp.bloqueada.collectAsState()

    // QR de un evento de Comunidad (ver `EnlacesEntrantes`): Perfil ›
    // Comunidad › evento, igual que si la persona hubiera llegado tocando.
    // Si el enlace llegó sin sesión, esto corre apenas termina el login.
    val eventoPendiente by EnlacesEntrantes.eventoComunidad.collectAsState()
    LaunchedEffect(eventoPendiente, bloqueada) {
        if (bloqueada) return@LaunchedEffect
        val slug = eventoPendiente ?: return@LaunchedEffect
        navController.navigate("perfil") {
            popUpTo(navController.graph.findStartDestination().id)
            launchSingleTop = true
        }
        navController.navigate("comunidad")
        navController.navigate("comunidad/$slug")
        EnlacesEntrantes.consumirEventoComunidad()
    }

    // Push (F5). Al abrir la app con «Promociones y novedades» encendido se pide el
    // permiso de Android 13+ (una vez, como iOS) y se registra el token. Espera a que
    // se quite el bloqueo con huella, para no tapar el diálogo del sistema.
    val contexto = LocalContext.current
    val scope = rememberCoroutineScope()
    val pedirPermisoPush = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { concedido ->
        if (concedido) scope.launch { PushAndroid.registrar() }
    }
    var pushListo by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(bloqueada) {
        if (bloqueada || pushListo) return@LaunchedEffect
        pushListo = true
        // El DELETE que no se pudo confirmar al cerrar sesión, con el interruptor como esté.
        PushAndroid.reintentarBorrado()
        if (PushAndroid.pedirAlAbrir()) pedirPermisoPush.launch(Manifest.permission.POST_NOTIFICATIONS)
        else PushAndroid.registrar()
    }

    // Widget «Tus sellos Bijao»: datos frescos una vez al abrir, aunque la persona no entre
    // a Beneficios (como RootView en iOS). Solo si tiene el widget puesto.
    LaunchedEffect(Unit) { refrescarWidget(BijaoClientesApp.contexto) }

    // «Mi código en un toque» (accesos del ícono y tile de Ajustes rápidos), igual que
    // iOS. Va después del login y de la huella. La pestaña de destino termina el trabajo:
    // Inicio sube el brillo, Beneficios abre Bonos y Explorar pide la ubicación.
    val acceso by AccesosRapidos.pendiente.collectAsState()
    LaunchedEffect(acceso, bloqueada) {
        if (acceso == null || bloqueada) return@LaunchedEffect
        val destino = AccesosRapidos.tomarPendiente(contexto) ?: return@LaunchedEffect
        irAPestana(
            when (destino) {
                AccesosRapidos.Destino.CODIGO -> "inicio"
                AccesosRapidos.Destino.BONOS -> "beneficios"
                AccesosRapidos.Destino.CERCA -> "explorar"
            },
        )
        AccesosRapidos.llegar(destino)
    }

    // Tocar un push abre su pantalla con el mismo mapa que la bandeja de avisos; sin
    // enlace (o con uno que la app no conoce), Inicio.
    val avisoPendiente by AvisosPush.pendiente.collectAsState()
    LaunchedEffect(avisoPendiente, bloqueada) {
        if (bloqueada) return@LaunchedEffect
        val enlace = avisoPendiente ?: return@LaunchedEffect
        AvisosPush.consumir()
        val aviso = Notificacion(id = "", enlace = enlace.ifBlank { null })
        when {
            aviso.compraId != null -> navController.navigate("compra/${aviso.compraId}")
            aviso.calificarId != null -> navController.navigate("calificar/${aviso.calificarId}")
            aviso.bonoId != null -> navController.navigate("bono/${aviso.bonoId}")
            aviso.esBeneficios -> irAPestana("beneficios")
            aviso.creditoPublicId != null -> navController.navigate("credito/${aviso.creditoPublicId}")
            aviso.esContactos -> navController.navigate("contactos")
            aviso.cuentaDivididaCodigo != null -> contexto.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse("${AppConfig.CLIENTES_WEB_BASE_URL}/dividir/${aviso.cuentaDivididaCodigo}")),
            )
            else -> irAPestana("inicio")
        }
    }

    Scaffold(
        bottomBar = {
            // Plana a propósito (sin la pastilla de Material detrás del ícono
            // seleccionado ni elevación tonal): mismo lenguaje que la barra
            // inferior de la web (`ShellClientes.tsx`) y los tabs de iOS --
            // ícono+label en azul si está activo, gris si no.
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp,
                modifier = Modifier.drawBehind {
                    drawLine(
                        color = bordeTabs,
                        start = Offset(0f, 0f),
                        end = Offset(size.width, 0f),
                        strokeWidth = 1.dp.toPx(),
                    )
                },
            ) {
                TABS.forEach { tab ->
                    NavigationBarItem(
                        selected = rutaActual == tab.ruta,
                        onClick = {
                            irAPestana(tab.ruta)
                        },
                        icon = { Icon(tab.icono, contentDescription = tab.etiqueta) },
                        label = { Text(tab.etiqueta, style = MaterialTheme.typography.labelSmall) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            indicatorColor = Color.Transparent,
                        ),
                    )
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = "inicio",
            modifier = androidx.compose.ui.Modifier.padding(padding),
        ) {
            composable("inicio") {
                InicioScreen(
                    perfil = perfil,
                    negociosVinculadosAlRegistrarse = negociosVinculadosAlRegistrarse,
                    onToastVinculadosMostrado = onToastVinculadosMostrado,
                    onAbrirNotificaciones = { navController.navigate("notificaciones") },
                    onDividirCuenta = { navController.navigate("dividir") },
                    onVerWallet = { navController.navigate("wallet") },
                    onCalificar = { id -> navController.navigate("calificar/$id") },
                )
            }
            composable(
                "calificar/{compraId}",
                arguments = listOf(navArgument("compraId") { type = NavType.StringType }),
            ) { backStackEntry ->
                val compraId = backStackEntry.arguments?.getString("compraId") ?: return@composable
                CalificarScreen(
                    compraId = compraId,
                    onAtras = { navController.popBackStack() },
                    // «Ver mi tarjeta» tras ganar el sello: a la pestaña Beneficios.
                    onVerTarjeta = {
                        navController.navigate("beneficios") {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                )
            }
            composable("notificaciones") {
                NotificacionesScreen(
                    onCerrar = { navController.popBackStack() },
                    onCompraClick = { id -> navController.navigate("compra/$id") },
                    onContactosClick = { navController.navigate("contactos") },
                    onCreditoClick = { id -> navController.navigate("credito/$id") },
                    onCalificarClick = { id -> navController.navigate("calificar/$id") },
                    // Promoción: su cupón; si no alcanzó a crearse, la pestaña Beneficios.
                    onBonoClick = { id -> navController.navigate("bono/$id") },
                    onBeneficiosClick = {
                        navController.navigate("beneficios") {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                )
            }
            composable("contactos") {
                ContactosScreen(
                    miPerfil = perfil,
                    onAtras = { navController.popBackStack() },
                    onPersona = { usuario -> navController.navigate("persona/$usuario") },
                    onSolicitudes = { navController.navigate("contactos/solicitudes") },
                    onAjustes = { navController.navigate("contactos/ajustes") },
                )
            }
            composable("contactos/solicitudes") {
                SolicitudesScreen(
                    onAtras = { navController.popBackStack() },
                    onPersona = { usuario -> navController.navigate("persona/$usuario") },
                )
            }
            composable("contactos/ajustes") {
                AjustesContactosScreen(onAtras = { navController.popBackStack() })
            }
            composable(
                "persona/{usuario}",
                arguments = listOf(navArgument("usuario") { type = NavType.StringType }),
            ) { backStackEntry ->
                val usuario = backStackEntry.arguments?.getString("usuario") ?: return@composable
                PerfilPersonaScreen(usuario = usuario, onAtras = { navController.popBackStack() })
            }
            composable("creditos") {
                CreditosScreen(
                    onAtras = { navController.popBackStack() },
                    onCreditoClick = { id -> navController.navigate("credito/$id") },
                )
            }
            composable(
                "credito/{creditoId}",
                arguments = listOf(navArgument("creditoId") { type = NavType.StringType }),
            ) { backStackEntry ->
                val creditoId = backStackEntry.arguments?.getString("creditoId") ?: return@composable
                CreditoDetalleScreen(creditoId = creditoId, onAtras = { navController.popBackStack() })
            }
            composable("dividir") {
                DividirScreen(
                    onAtras = { navController.popBackStack() },
                    onVerMisCuentas = { navController.navigate("cuentas") },
                )
            }
            composable("cuentas") {
                MisCuentasScreen(onAtras = { navController.popBackStack() })
            }
            composable("wallet") {
                WalletScreen(onAtras = { navController.popBackStack() })
            }
            composable("explorar") {
                ExplorarScreen(onNegocioClick = { id -> navController.navigate("negocio/$id") })
            }
            composable(
                "negocio/{negocioId}",
                arguments = listOf(navArgument("negocioId") { type = NavType.StringType }),
            ) { backStackEntry ->
                val negocioId = backStackEntry.arguments?.getString("negocioId") ?: return@composable
                NegocioDetalleScreen(negocioId = negocioId, onAtras = { navController.popBackStack() })
            }
            composable("beneficios") {
                BeneficiosScreen(
                    onBonoClick = { id -> navController.navigate("bono/$id") },
                    onTarjetaClick = { id -> navController.navigate("tarjeta/$id") },
                    onIrInicio = { irAPestana("inicio") },
                    onIrExplorar = { irAPestana("explorar") },
                )
            }
            composable(
                "bono/{bonoId}",
                arguments = listOf(navArgument("bonoId") { type = NavType.StringType }),
            ) { backStackEntry ->
                val bonoId = backStackEntry.arguments?.getString("bonoId") ?: return@composable
                BonoDetalleScreen(
                    bonoId = bonoId,
                    onAtras = { navController.popBackStack() },
                    onNegocioClick = { id -> navController.navigate("negocio/$id") },
                )
            }
            composable(
                "tarjeta/{recompensaId}",
                arguments = listOf(navArgument("recompensaId") { type = NavType.StringType }),
            ) { backStackEntry ->
                val recompensaId = backStackEntry.arguments?.getString("recompensaId") ?: return@composable
                TarjetaDetalleScreen(recompensaId = recompensaId, onAtras = { navController.popBackStack() })
            }
            composable("favoritos") {
                FavoritosScreen(
                    onNegocioClick = { id -> navController.navigate("negocio/$id") },
                    onExplorar = { irAPestana("explorar") },
                )
            }
            composable("perfil") {
                PerfilScreen(
                    perfil = perfil,
                    onEditar = { navController.navigate("perfil/editar") },
                    onVerHistorial = { navController.navigate("historial") },
                    onVerContactos = { navController.navigate("contactos") },
                    onVerCreditos = { navController.navigate("creditos") },
                    onVerComunidad = { navController.navigate("comunidad") },
                    onVerTarjeta = { navController.navigate("perfil/tarjeta") },
                    onPerfilActualizado = onPerfilActualizado,
                )
            }
            composable("perfil/tarjeta") {
                app.bijao.clientes.ui.perfil.MiTarjetaScreen(onAtras = { navController.popBackStack() })
            }
            composable("perfil/editar") {
                EditarPerfilScreen(
                    perfil = perfil,
                    onPerfilActualizado = onPerfilActualizado,
                    onCerrar = { navController.popBackStack() },
                )
            }
            composable("comunidad") {
                ComunidadScreen(
                    onAtras = { navController.popBackStack() },
                    onEventoClick = { slug -> navController.navigate("comunidad/$slug") },
                )
            }
            composable(
                "comunidad/{slug}",
                arguments = listOf(navArgument("slug") { type = NavType.StringType }),
            ) { backStackEntry ->
                val slug = backStackEntry.arguments?.getString("slug") ?: return@composable
                EventoComunidadScreen(slug = slug, onAtras = { navController.popBackStack() })
            }
            composable("historial") {
                HistorialScreen(
                    onAtras = { navController.popBackStack() },
                    onCompraClick = { id -> navController.navigate("compra/$id") },
                    onConsumoClick = { id -> navController.navigate("consumo/$id") },
                )
            }
            composable(
                "compra/{compraId}",
                arguments = listOf(navArgument("compraId") { type = NavType.StringType }),
            ) { backStackEntry ->
                val compraId = backStackEntry.arguments?.getString("compraId") ?: return@composable
                CompraDetalleScreen(compraId = compraId, onAtras = { navController.popBackStack() })
            }
            composable(
                "consumo/{consumoId}",
                arguments = listOf(navArgument("consumoId") { type = NavType.StringType }),
            ) { backStackEntry ->
                val consumoId = backStackEntry.arguments?.getString("consumoId") ?: return@composable
                ConsumoDetalleScreen(consumoId = consumoId, onAtras = { navController.popBackStack() })
            }
        }
    }
}
