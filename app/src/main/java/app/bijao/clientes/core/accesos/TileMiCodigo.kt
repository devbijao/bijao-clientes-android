package app.bijao.clientes.core.accesos

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import app.bijao.clientes.MainActivity
import app.bijao.clientes.R

/**
 * Si el tile pide desbloquear el teléfono antes de abrir la app (`unlockAndRun`).
 *
 * Solo antes de Android 14. Desde Android 14 el tile abre la app con un `PendingIntent`, y
 * el sistema ya pide desbloquear antes de abrirlo. Si además se usa `unlockAndRun`, se
 * piden dos desbloqueos y el segundo se pierde: el teléfono queda desbloqueado, pero la
 * app no se abre. Pasó en la prueba de humo de la vc19, en API 37.
 */
internal fun tilePideDesbloquear(sdk: Int, bloqueado: Boolean): Boolean = bloqueado && sdk < 34

/**
 * Tile «Mi código» de Ajustes rápidos: abre la app directo en el QR de Inicio, con el
 * brillo al máximo. Es el gemelo del control de iOS (Centro de control, pantalla
 * bloqueada y botón de Acción). La persona lo agrega desde el editor de Ajustes rápidos.
 *
 * Con el teléfono bloqueado primero pide desbloquearlo: el QR no se muestra sobre la
 * pantalla de bloqueo. Si además está activo el bloqueo de la app, después pide la huella.
 */
class TileMiCodigo : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        val tile = qsTile ?: return
        // Abre algo, no prende ni apaga nada: queda «inactivo», como el lector de QR del sistema.
        tile.state = Tile.STATE_INACTIVE
        tile.label = getString(R.string.acceso_mi_codigo)
        tile.updateTile()
    }

    override fun onClick() {
        super.onClick()
        if (tilePideDesbloquear(Build.VERSION.SDK_INT, isLocked)) unlockAndRun { abrirCodigo() } else abrirCodigo()
    }

    private fun abrirCodigo() {
        val intent = Intent(this, MainActivity::class.java)
            .setAction(AccesosRapidos.ACCION_CODIGO)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) {
            // Desde Android 14 solo se acepta con PendingIntent (con Intent lanza una excepción).
            val pendiente = PendingIntent.getActivity(
                this, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            startActivityAndCollapse(pendiente)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
