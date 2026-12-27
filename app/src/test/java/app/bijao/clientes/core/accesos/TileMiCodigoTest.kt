package app.bijao.clientes.core.accesos

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Cuándo el tile «Mi código» pide desbloquear por su cuenta (ver [tilePideDesbloquear]). */
class TileMiCodigoTest {
    @Test
    fun desbloqueadoNuncaPide() {
        assertFalse(tilePideDesbloquear(sdk = 26, bloqueado = false))
        assertFalse(tilePideDesbloquear(sdk = 37, bloqueado = false))
    }

    @Test
    fun bloqueadoAntesDeAndroid14Pide() {
        assertTrue(tilePideDesbloquear(sdk = 26, bloqueado = true))
        assertTrue(tilePideDesbloquear(sdk = 33, bloqueado = true))
    }

    @Test
    fun bloqueadoDesdeAndroid14LoPideElSistema() {
        assertFalse(tilePideDesbloquear(sdk = 34, bloqueado = true))
        assertFalse(tilePideDesbloquear(sdk = 37, bloqueado = true))
    }
}
