package app.bijao.clientes.core.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.view.View
import android.widget.RemoteViews
import app.bijao.clientes.MainActivity
import app.bijao.clientes.R

/**
 * Widget «Tus sellos Bijao» de la pantalla de inicio. Es el gemelo de `TarjetaWidget.swift`
 * de iOS: muestra la tarjeta más cerca del premio o el premio que ya llegó a Bonos, con
 * los mismos textos. Por defecto ocupa 2×2 (el pequeño de iOS) y se puede ensanchar a
 * 4×2 (el mediano).
 *
 * Usa RemoteViews clásico, sin Glance, para no sumar dependencias. Pinta lo que la app
 * dejó en [TarjetaWidgetSnapshot] y nunca va a la red: la app lo actualiza al cargar
 * Beneficios y al abrir (`ActualizarWidget.kt`). Tocarlo abre la app, como en iOS.
 */
class WidgetTarjeta : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        manager.updateAppWidget(ids, vista(context))
    }

    companion object {
        private const val COLOR_BIJAO = 0x1A5FC4
        private val PUNTOS = intArrayOf(
            R.id.widget_punto_0, R.id.widget_punto_1, R.id.widget_punto_2, R.id.widget_punto_3,
            R.id.widget_punto_4, R.id.widget_punto_5, R.id.widget_punto_6, R.id.widget_punto_7,
            R.id.widget_punto_8, R.id.widget_punto_9,
        )

        /** ¿La persona tiene el widget en su pantalla de inicio? */
        fun instalado(context: Context): Boolean =
            ids(context).isNotEmpty()

        /** Vuelve a pintar todos los widgets con el snapshot guardado. */
        fun actualizar(context: Context) {
            val ids = ids(context)
            if (ids.isNotEmpty()) AppWidgetManager.getInstance(context).updateAppWidget(ids, vista(context))
        }

        private fun ids(context: Context): IntArray =
            AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, WidgetTarjeta::class.java))

        private fun vista(context: Context): RemoteViews {
            val v = RemoteViews(context.packageName, R.layout.widget_tarjeta)
            val abrir = Intent(context, MainActivity::class.java)
                .setAction(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            v.setOnClickPendingIntent(
                R.id.widget_raiz,
                PendingIntent.getActivity(context, 0, abrir, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT),
            )

            val s = TarjetaWidgetSnapshot.cargar(context)
            if (s == null) {
                // «Abre Bijao para ver tus sellos», sobre blanco (la app no tiene modo oscuro).
                v.setInt(R.id.widget_fondo, "setColorFilter", Color.WHITE)
                v.setViewVisibility(R.id.widget_sombra, View.GONE)
                v.setViewVisibility(R.id.widget_contenido, View.GONE)
                v.setViewVisibility(R.id.widget_vacio, View.VISIBLE)
                return v
            }
            v.setInt(R.id.widget_fondo, "setColorFilter", colorTarjeta(s.color))
            v.setViewVisibility(R.id.widget_sombra, View.VISIBLE)
            v.setViewVisibility(R.id.widget_contenido, View.VISIBLE)
            v.setViewVisibility(R.id.widget_vacio, View.GONE)

            v.setTextViewText(R.id.widget_negocio, s.negocioNombre)
            // El titular siempre dice algo, aunque la tarjeta no traiga el texto del premio.
            v.setTextViewText(
                R.id.widget_titulo,
                if (s.premioListo) "¡Ganaste ${s.premioTexto ?: "tu premio"}!" else s.premioTexto ?: "Sigue sumando sellos",
            )

            if (s.premioListo) {
                v.setViewVisibility(R.id.widget_puntos, View.GONE)
                v.setViewVisibility(R.id.widget_barra, View.GONE)
                v.setViewVisibility(R.id.widget_faltan, View.GONE)
                v.setViewVisibility(R.id.widget_premio_listo, View.VISIBLE)
                return v
            }
            v.setViewVisibility(R.id.widget_premio_listo, View.GONE)
            v.setViewVisibility(R.id.widget_faltan, View.VISIBLE)
            v.setTextViewText(R.id.widget_faltan, if (s.faltan == 1) "Te falta 1 sello" else "Te faltan ${s.faltan} sellos")

            // Puntos hasta 10 sellos; con más, una barra (como iOS). Con meta 1, ninguno.
            when {
                s.meta <= 1 -> {
                    v.setViewVisibility(R.id.widget_puntos, View.GONE)
                    v.setViewVisibility(R.id.widget_barra, View.GONE)
                }
                s.meta <= PUNTOS.size -> {
                    v.setViewVisibility(R.id.widget_puntos, View.VISIBLE)
                    v.setViewVisibility(R.id.widget_barra, View.GONE)
                    PUNTOS.forEachIndexed { i, id ->
                        v.setViewVisibility(id, if (i < s.meta) View.VISIBLE else View.GONE)
                        v.setImageViewResource(id, if (i < s.saldo) R.drawable.widget_punto_lleno else R.drawable.widget_punto_vacio)
                    }
                }
                else -> {
                    v.setViewVisibility(R.id.widget_puntos, View.GONE)
                    v.setViewVisibility(R.id.widget_barra, View.VISIBLE)
                    v.setProgressBar(R.id.widget_barra, s.meta, s.saldo.coerceIn(0, s.meta), false)
                }
            }
            return v
        }

        /** El color que eligió el negocio, como en la app; sin él (o si no se entiende), el azul de Bijao. */
        private fun colorTarjeta(hex: String?): Int {
            val n = hex?.removePrefix("#")?.takeIf { it.length == 6 }?.toIntOrNull(16) ?: COLOR_BIJAO
            return Color.rgb((n shr 16) and 0xFF, (n shr 8) and 0xFF, n and 0xFF)
        }
    }
}
