package com.example.pizzeriailnono

import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.rules.ExternalResource

// Las pruebas que abren MainActivity necesitan una cuenta autorizada y una sesión iniciada.
// Esta regla crea la cuenta antes de abrir la actividad (y la borra al terminar); la sesión se inicia
// por la pantalla de acceso, con iniciarSesion().
class CuentaDePruebaRule : ExternalResource() {

    override fun before() {
        borrarCredenciales()
        val resultado = ServicioAuth(AlmacenPreferencias(contexto())).crearCuenta(USUARIO, CLAVE, CLAVE)
        check(resultado is ResultadoAuth.ExitoConCodigo) { "No se pudo crear la cuenta de prueba: $resultado" }
        codigoRecuperacion = resultado.codigoRecuperacion
    }

    override fun after() = borrarCredenciales()

    private fun contexto() = InstrumentationRegistry.getInstrumentation().targetContext

    private fun borrarCredenciales() {
        contexto().getSharedPreferences(AlmacenPreferencias.ARCHIVO, android.content.Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    companion object {
        const val USUARIO = "tester"
        const val CLAVE = "prueba1234"
        var codigoRecuperacion: String = ""
            private set
    }
}

// Espera a que aparezca un texto. Justo tras abrir la actividad la ventana puede no estar aún registrada
// en Compose (más aún en emuladores lentos): en ese caso fetchSemanticsNodes lanza IllegalStateException y se reintenta.
fun ComposeTestRule.esperarTextoEnPantalla(texto: String, substring: Boolean = false, timeoutMs: Long = 30_000) {
    val fin = System.currentTimeMillis() + timeoutMs
    while (true) {
        val aparecio = try {
            onAllNodesWithText(texto, substring).fetchSemanticsNodes().isNotEmpty()
        } catch (e: IllegalStateException) {
            false
        }
        if (aparecio) break
        if (System.currentTimeMillis() > fin) throw AssertionError("No apareció el texto '$texto' en $timeoutMs ms.")
        Thread.sleep(200)
    }
    waitForIdle()
}

// Escribe las credenciales de prueba y entra. No espera a que cargue el inicio: cada prueba espera lo suyo.
fun ComposeTestRule.iniciarSesion(usuario: String = CuentaDePruebaRule.USUARIO, clave: String = CuentaDePruebaRule.CLAVE) {
    esperarTextoEnPantalla("Entrar")
    onNodeWithText("Usuario").performTextInput(usuario)
    onNodeWithText("Contraseña").performTextInput(clave)
    onNodeWithText("Entrar").performScrollTo().performClick()
}
