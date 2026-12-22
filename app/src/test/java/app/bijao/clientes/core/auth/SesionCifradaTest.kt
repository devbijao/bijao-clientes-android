package app.bijao.clientes.core.auth

import io.github.jan.supabase.auth.SessionManager
import io.github.jan.supabase.auth.exception.NoSessionFoundException
import io.github.jan.supabase.auth.user.UserSession
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Test
import java.util.Base64

/** La lógica de [SesionCifrada] con el Keystore y las preferencias reemplazados por falsos. */
class SesionCifradaTest {

    private class AlmacenFalso : SesionCifrada.Almacen {
        var valor: String? = null
        override fun leer() = valor
        override fun guardar(valor: String) { this.valor = valor }
        override fun borrar() { valor = null }
    }

    /** Reversible y reconocible; con [falla] se comporta como un Keystore caído. */
    private class CifradorFalso : SesionCifrada.Cifrador {
        var falla = false
        override fun cifrar(texto: String): String {
            check(!falla) { "Keystore caído" }
            return "C:" + Base64.getEncoder().encodeToString(texto.reversed().toByteArray())
        }
        override fun descifrar(cifrado: String): String {
            check(!falla && cifrado.startsWith("C:")) { "No se puede descifrar" }
            return String(Base64.getDecoder().decode(cifrado.removePrefix("C:"))).reversed()
        }
    }

    /** Hace de `SettingsSessionManager`: la sesión en claro de las versiones anteriores. */
    private class ViejaFalsa(var sesion: UserSession? = null) : SessionManager {
        var fallaAlBorrar = false
        override suspend fun saveSession(session: UserSession) { sesion = session }
        override suspend fun loadSession() = sesion ?: throw NoSessionFoundException()
        override suspend fun deleteSession() {
            check(!fallaAlBorrar) { "No se pudo borrar" }
            sesion = null
        }
    }

    private val almacen = AlmacenFalso()
    private val cifrador = CifradorFalso()
    private val vieja = ViejaFalsa()
    private val gestor = SesionCifrada(almacen, cifrador, vieja, avisar = { _, _ -> })

    private val sesion = UserSession(
        accessToken = "token-de-acceso",
        refreshToken = "token-de-refresco",
        expiresIn = 3600,
        tokenType = "bearer",
    )

    private fun assertMisma(esperada: UserSession, real: UserSession?) {
        assertNotNull(real)
        assertEquals(esperada.accessToken, real!!.accessToken)
        assertEquals(esperada.refreshToken, real.refreshToken)
        assertEquals(esperada.expiresAt, real.expiresAt)
    }

    private fun assertSinTextoEnClaro() {
        val guardado = almacen.valor
        assertNotNull(guardado)
        assertFalse(guardado!!.contains("token-de-acceso"))
        assertFalse(guardado.contains("token-de-refresco"))
    }

    @Test
    fun `migra la sesion en claro sin pedir login`() = runBlocking {
        vieja.sesion = sesion

        assertMisma(sesion, gestor.loadSession())
        assertSinTextoEnClaro()
        assertNull("La sesión en claro se borra", vieja.sesion)

        // El arranque siguiente ya la lee cifrada.
        assertMisma(sesion, gestor.loadSession())
    }

    @Test
    fun `sin sesion guardada lanza NoSessionFoundException como pide el SDK`() = runBlocking {
        try {
            gestor.loadSession()
            fail("Debía lanzar NoSessionFoundException")
        } catch (_: NoSessionFoundException) {
        }
        assertNull(gestor.loadSessionOrNull())
        assertNull(almacen.valor)
    }

    @Test
    fun `si no se puede descifrar la sesion queda cerrada sin crash`() = runBlocking {
        almacen.valor = "otra-llave"

        assertNull(gestor.loadSessionOrNull())
        assertNull("Se borra lo que no se pudo descifrar", almacen.valor)
    }

    @Test
    fun `si no se puede cifrar al migrar se conserva la vieja para reintentar`() = runBlocking {
        vieja.sesion = sesion
        cifrador.falla = true

        assertMisma(sesion, gestor.loadSession())
        assertNull(almacen.valor)
        assertMisma(sesion, vieja.sesion)

        // Con el Keystore de vuelta, el próximo arranque termina la migración.
        cifrador.falla = false
        assertMisma(sesion, gestor.loadSession())
        assertSinTextoEnClaro()
        assertNull(vieja.sesion)
    }

    @Test
    fun `si la migracion fallo el primer guardado cifrado borra la vieja`() = runBlocking {
        vieja.sesion = sesion
        cifrador.falla = true
        assertMisma(sesion, gestor.loadSession())

        // En la misma ejecución el SDK renueva el token y esta vez sí se puede cifrar.
        cifrador.falla = false
        val renovada = sesion.copy(accessToken = "token-nuevo")
        gestor.saveSession(renovada)

        assertNull("No queda nada en claro con el refresh token rotado", vieja.sesion)
        assertMisma(renovada, gestor.loadSession())
    }

    @Test
    fun `guardar cifra y borrar limpia la cifrada y la vieja`() = runBlocking {
        gestor.saveSession(sesion)
        assertSinTextoEnClaro()
        assertMisma(sesion, gestor.loadSession())

        vieja.sesion = sesion
        gestor.deleteSession()
        assertNull(almacen.valor)
        assertNull(vieja.sesion)
        assertNull(gestor.loadSessionOrNull())
    }

    @Test
    fun `si no se puede cifrar al guardar no queda nada en claro`() = runBlocking {
        gestor.saveSession(sesion)
        cifrador.falla = true

        gestor.saveSession(sesion)

        assertNull("Lo anterior trae un refresh token rotado: se borra", almacen.valor)
        assertNull(vieja.sesion)
    }

    @Test
    fun `si borrar la vieja falla la sesion igual carga`() = runBlocking {
        vieja.sesion = sesion
        vieja.fallaAlBorrar = true

        assertMisma(sesion, gestor.loadSession())
        assertSinTextoEnClaro()
    }
}
