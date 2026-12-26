package app.bijao.clientes.core.seguridad

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** La gracia de un minuto en segundo plano, medida con `elapsedRealtime` (ms desde el arranque). */
class BloqueoAppTest {
    private val desde = 5_000_000L

    @Test
    fun sinHaberIdoAFondoNoBloquea() {
        assertFalse(BloqueoApp.pasoLaGracia(null, desde + 3_600_000L))
    }

    @Test
    fun antesDeUnMinutoNoBloquea() {
        assertFalse(BloqueoApp.pasoLaGracia(desde, desde + 59_999L))
        assertFalse(BloqueoApp.pasoLaGracia(desde, desde + 60_000L))
    }

    @Test
    fun despuesDeUnMinutoBloquea() {
        assertTrue(BloqueoApp.pasoLaGracia(desde, desde + 60_001L))
        assertTrue(BloqueoApp.pasoLaGracia(desde, desde + 6 * 3_600_000L))
    }
}
