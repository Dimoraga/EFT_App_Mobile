package com.example.pizzeriailnono

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

// Acceso a la app: inicio de sesión, errores, restablecimiento de contraseña y cierre de sesión
@RunWith(AndroidJUnit4::class)
class AutenticacionTest {

    @get:Rule
    val cuenta = CuentaDePruebaRule()

    @get:Rule
    val rule = createEmptyComposeRule()

    private fun esperarTexto(texto: String, substring: Boolean = false) {
        rule.esperarTextoEnPantalla(texto, substring)
    }

    @Test
    fun alAbrirPideCredencialesYNoMuestraLaApp() {
        ActivityScenario.launch(MainActivity::class.java).use {
            esperarTexto("Entrar")
            rule.onNodeWithText("Usuario").assertIsDisplayed()
            rule.onNodeWithText("Ver menú").assertDoesNotExist()
            rule.onNodeWithContentDescription("Abrir menú").assertDoesNotExist()
        }
    }

    @Test
    fun credencialesIncorrectasMuestranErrorYNoDejanEntrar() {
        ActivityScenario.launch(MainActivity::class.java).use {
            rule.iniciarSesion(clave = "incorrecta99")
            esperarTexto("Usuario o contraseña incorrectos.", substring = true)
            rule.onNodeWithText("Ver menú").assertDoesNotExist()
        }
    }

    @Test
    fun credencialesCorrectasAbrenLaApp() {
        ActivityScenario.launch(MainActivity::class.java).use {
            rule.iniciarSesion()
            esperarTexto("Ver menú")
            rule.onNodeWithText("Entrar").assertDoesNotExist()
        }
    }

    @Test
    fun cerrarSesionVuelveALaPantallaDeAcceso() {
        ActivityScenario.launch(MainActivity::class.java).use {
            rule.iniciarSesion()
            esperarTexto("Ver menú")
            rule.onNodeWithContentDescription("Abrir menú").performClick()
            rule.onNodeWithText("Cerrar sesión").performClick()
            esperarTexto("Entrar")
            rule.onNodeWithText("Ver menú").assertDoesNotExist()
        }
    }

    @Test
    fun restablecerContrasenaConElCodigoDeRecuperacion() {
        ActivityScenario.launch(MainActivity::class.java).use {
            esperarTexto("Entrar")
            rule.onNodeWithText("¿Olvidaste tu contraseña?").performClick()
            esperarTexto("Restablecer contraseña")
            rule.onNodeWithText("Usuario").performTextInput(CuentaDePruebaRule.USUARIO)
            rule.onNodeWithText("Código de recuperación").performTextInput(CuentaDePruebaRule.codigoRecuperacion)
            rule.onNodeWithText("Nueva contraseña").performTextInput("nueva5678")
            rule.onNodeWithText("Repite la nueva contraseña").performTextInput("nueva5678")
            rule.onNodeWithText("Cambiar contraseña").performScrollTo().performClick()

            // Se entrega un código nuevo y luego se vuelve a la pantalla de acceso
            esperarTexto("Guarda tu código de recuperación")
            rule.onNodeWithText("Ya lo guardé").performClick()
            esperarTexto("Contraseña actualizada.", substring = true)

            // La contraseña anterior ya no sirve; la nueva sí
            rule.iniciarSesion(clave = CuentaDePruebaRule.CLAVE)
            esperarTexto("Usuario o contraseña incorrectos.", substring = true)
            rule.onNodeWithText("Contraseña").performTextInput("nueva5678")
            rule.onNodeWithText("Entrar").performScrollTo().performClick()
            esperarTexto("Ver menú")
        }
    }

    @Test
    fun codigoDeRecuperacionIncorrectoNoCambiaLaContrasena() {
        ActivityScenario.launch(MainActivity::class.java).use {
            esperarTexto("Entrar")
            rule.onNodeWithText("¿Olvidaste tu contraseña?").performClick()
            esperarTexto("Restablecer contraseña")
            rule.onNodeWithText("Usuario").performTextInput(CuentaDePruebaRule.USUARIO)
            rule.onNodeWithText("Código de recuperación").performTextInput("AAAA-BBBB-CCCC-DDDD")
            rule.onNodeWithText("Nueva contraseña").performTextInput("nueva5678")
            rule.onNodeWithText("Repite la nueva contraseña").performTextInput("nueva5678")
            rule.onNodeWithText("Cambiar contraseña").performScrollTo().performClick()
            esperarTexto("Usuario o código de recuperación incorrectos.", substring = true)
        }
    }
}
