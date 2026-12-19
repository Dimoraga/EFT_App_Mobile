package com.example.pizzeriailnono

import android.os.ParcelFileDescriptor
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Rule
import org.junit.rules.RuleChain
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FlujoPedidoTest {

    private val rule = createAndroidComposeRule<MainActivity>()

    // La cuenta debe existir antes de abrir la actividad: por eso va como regla exterior
    @get:Rule
    val reglas: RuleChain = RuleChain.outerRule(CuentaDePruebaRule()).around(rule)

    // La carga corre en una corrutina del ViewModel, así que la prueba espera a que aparezca el contenido
    private fun esperarTexto(texto: String) {
        rule.waitUntil(timeoutMillis = 20_000) {
            rule.onAllNodesWithText(texto, substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        rule.waitForIdle()
    }

    // Carga larga para que el mensaje siga visible al comprobarlo, aunque el emulador sea lento
    private fun alargarCarga() {
        PizzeriaViewModel.duracionCargaMs = 8_000
    }

    @After
    fun restaurarCarga() {
        PizzeriaViewModel.duracionCargaMs = DURACION_CARGA_MS
    }

    private fun abrirDelMenu(opcion: String) {
        rule.onNodeWithContentDescription("Abrir menú").performClick()
        rule.onNodeWithText(opcion).performClick()
    }

    @Before
    fun esperarCargaInicial() {
        AlmacenPedidos.reiniciar()   // los pedidos son globales: cada prueba parte de un día vacío
        rule.iniciarSesion()
        esperarTexto("Ver menú")
    }

    private fun llenarDatos(nombre: String = "Camila Rojas", telefono: String = "912345678") {
        rule.onNodeWithText("Ver menú").performClick()
        rule.onNodeWithText("Nombre").performTextInput(nombre)
        rule.onNodeWithText("Dirección").performTextInput("Av. Providencia 1234")
        rule.onNodeWithText("Teléfono (9 dígitos)").performTextInput(telefono)
        rule.onNodeWithText("Correo electrónico").performTextInput("camila@correo.cl")
        rule.onNodeWithText("Seleccionar comuna").performScrollTo().performClick()
        rule.onNodeWithText("Providencia").performScrollTo().performClick()
        rule.onNodeWithText("Continuar").performScrollTo().performClick()
    }

    @Test
    fun datosInvalidosMuestranError() {
        rule.onNodeWithText("Ver menú").performClick()
        rule.onNodeWithText("Continuar").performScrollTo().performClick()
        rule.onNodeWithText("Ingresa tu nombre.").assertIsDisplayed()
    }

    @Test
    fun telefonoInvalidoMuestraError() {
        llenarDatos(telefono = "123")
        rule.onNodeWithText("Teléfono inválido", substring = true).assertIsDisplayed()
    }

    @Test
    fun pedidoCompletoDescuentaYSeAvanzaElEstado() {
        llenarDatos()
        rule.onNodeWithText("Elige tus pizzas").assertIsDisplayed()

        // Sin pizzas no se puede continuar
        rule.onNodeWithText("Ver resumen (0)").performClick()
        rule.onNodeWithText("Elige al menos una pizza", substring = true).assertIsDisplayed()

        // Cinco Margarita => descuento por cantidad
        repeat(5) { rule.onAllNodesWithText("+")[0].performClick() }
        rule.onNodeWithText("Ya tienes el 10%", substring = true).assertIsDisplayed()
        rule.onNodeWithText("Ver resumen (5)").performClick()

        rule.onNodeWithText("Resumen del pedido").assertIsDisplayed()
        rule.onNodeWithText("Confirmar pedido").performClick()
        rule.onNodeWithText("¡Pedido confirmado!", substring = true).assertIsDisplayed()

        rule.onNodeWithText("Ver pedidos del día").performScrollTo().performClick()
        esperarTexto("Camila Rojas")
        rule.onNodeWithText("Camila Rojas").assertIsDisplayed()
        rule.onNodeWithText("Estado: En preparación").assertIsDisplayed()

        rule.onNodeWithText("Avanzar a 'Listo'").performClick()
        rule.onNodeWithText("Estado: Listo").assertIsDisplayed()
        rule.onNodeWithText("Avanzar a 'En camino'").performClick()
        rule.onNodeWithText("Estado: En camino").assertIsDisplayed()

        // Los totales se actualizan al avanzar el estado
        rule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Completados: 1 · Pendientes: 0"))
        rule.onNodeWithText("Completados: 1 · Pendientes: 0").assertIsDisplayed()

        // 5 Margarita consumieron 5 de masa (20 -> 15)
        rule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Masa: 15 de 20 unidades", substring = true))
        rule.onNodeWithText("Masa: 15 de 20 unidades", substring = true).assertIsDisplayed()

        // El cliente queda registrado y aparece en su resumen
        rule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Inicio"))
        rule.onNodeWithText("Inicio").performClick()
        abrirDelMenu("Clientes")
        esperarTexto("Clientes registrados: 1")
        rule.onNodeWithText("Camila Rojas").assertIsDisplayed()
        rule.onNodeWithText("Pedidos hoy: 1", substring = true).assertIsDisplayed()
    }

    @Test
    fun menuNavegaALasTresSeccionesMostrandoElProgreso() {
        alargarCarga()
        val secciones = listOf(
            Triple("Clientes", "Generando resumen de clientes…", "Aún no hay clientes registrados"),
            Triple("Productos", "Cargando productos…", "Margarita"),
            Triple("Pedidos", "Generando resumen de pedidos…", "No se registraron pedidos hoy.")
        )
        for ((opcion, mensaje, contenido) in secciones) {
            abrirDelMenu(opcion)
            rule.onNodeWithText(mensaje).assertIsDisplayed()
            esperarTexto(contenido)
            rule.onNodeWithText(mensaje).assertDoesNotExist()
            // El menú solo está en la pantalla principal
            rule.onNodeWithContentDescription("Abrir menú").assertDoesNotExist()
            rule.onNodeWithContentDescription("Volver atrás").performClick()
            esperarTexto("Ver menú")
            // En la pantalla principal no hay a dónde volver
            rule.onNodeWithContentDescription("Volver atrás").assertDoesNotExist()
        }
    }

    @Test
    fun laFlechaRetrocedeUnPasoYConservaLosDatos() {
        llenarDatos()
        rule.onNodeWithText("Elige tus pizzas").assertIsDisplayed()

        rule.onNodeWithContentDescription("Volver atrás").performClick()
        rule.onNodeWithText("Tus datos").assertIsDisplayed()
        rule.onNodeWithText("Camila Rojas").assertExists()

        rule.onNodeWithContentDescription("Volver atrás").performClick()
        rule.onNodeWithText("Ver menú").assertIsDisplayed()
    }

    @Test
    fun atrasEnInicioEnviaLaAppAlFondoSinCerrarla() {
        val actividad = rule.activity
        rule.runOnUiThread { actividad.onBackPressedDispatcher.onBackPressed() }
        rule.waitUntil(5_000) { rule.activityRule.scenario.state == Lifecycle.State.CREATED }
        assertFalse(actividad.isFinishing)

        // Al volver es la misma actividad y el contenido reaparece
        val salida = InstrumentationRegistry.getInstrumentation().uiAutomation
            // Mismo intent que el ícono del launcher: trae la tarea existente en vez de crear otra actividad
            .executeShellCommand("am start -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -n ${actividad.packageName}/.MainActivity")
        ParcelFileDescriptor.AutoCloseInputStream(salida).use { it.readBytes() }   // espera a que el comando termine
        rule.waitUntil(5_000) { rule.activityRule.scenario.state == Lifecycle.State.RESUMED }
        esperarTexto("Ver menú")
        rule.onNodeWithText("Ver menú").assertIsDisplayed()
    }

    @Test
    fun volverDuranteLaCargaLaCancela() {
        alargarCarga()
        abrirDelMenu("Clientes")
        rule.onNodeWithText("Generando resumen de clientes…").assertIsDisplayed()
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.onNodeWithText("Ver menú").assertIsDisplayed()
        rule.onNodeWithText("Generando resumen de clientes…").assertDoesNotExist()
    }

    @Test
    fun girarDuranteLaCargaLaConservaYLaTermina() {
        alargarCarga()
        abrirDelMenu("Pedidos")
        rule.onNodeWithText("Calculando totales y estados").assertIsDisplayed()

        rule.activityRule.scenario.recreate()   // lo mismo que ocurre al girar el teléfono

        rule.onNodeWithText("Generando resumen de pedidos…").assertIsDisplayed()
        esperarTexto("No se registraron pedidos hoy.")
        rule.onNodeWithText("Generando resumen de pedidos…").assertDoesNotExist()
    }

    @Test
    fun noSePuedePasarDelStock() {
        llenarDatos()
        // Combo Familiar usa 3 de masa: con 20 de masa solo caben 6 combos
        // El Combo es el último de la lista: hay que desplazarse para que exista en pantalla
        rule.onNode(hasScrollToNodeAction()).performScrollToIndex(5)   // la posición 0 es el encabezado
        repeat(8) { rule.onAllNodesWithText("+").onLast().performClick() }
        rule.onNodeWithText("Ver resumen (6)").assertIsEnabled()
    }
}
