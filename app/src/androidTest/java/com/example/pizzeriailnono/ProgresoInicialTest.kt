package com.example.pizzeriailnono

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

// La carga inicial: la actividad se abre dentro de la prueba, para alargar la carga antes
@RunWith(AndroidJUnit4::class)
class ProgresoInicialTest {

    @get:Rule
    val cuenta = CuentaDePruebaRule()

    @get:Rule
    val rule = createEmptyComposeRule()

    @After
    fun restaurarCarga() {
        PizzeriaViewModel.duracionCargaMs = DURACION_CARGA_MS
    }

    @Test
    fun alAbrirMuestraElProgresoYLuegoElInicio() {
        PizzeriaViewModel.duracionCargaMs = 8_000
        ActivityScenario.launch(MainActivity::class.java).use {
            rule.iniciarSesion()   // la carga empieza al abrir la app y sigue tras entrar
            rule.waitUntil(20_000) { rule.onAllNodesWithText("Cargando datos…").fetchSemanticsNodes().isNotEmpty() }
            rule.onNodeWithText("Cargando datos…").assertIsDisplayed()
            rule.onNodeWithText("Preparando el menú y el stock").assertIsDisplayed()
            rule.onNodeWithText("Ver menú").assertDoesNotExist()
            // Mientras carga no se puede abrir el menú
            rule.onNodeWithContentDescription("Abrir menú").assertIsNotEnabled()

            rule.waitUntil(20_000) { rule.onAllNodesWithText("Ver menú").fetchSemanticsNodes().isNotEmpty() }
            rule.onNodeWithText("Cargando datos…").assertDoesNotExist()
        }
    }
}
