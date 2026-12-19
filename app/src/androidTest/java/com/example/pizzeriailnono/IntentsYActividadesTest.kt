package com.example.pizzeriailnono

import android.app.Activity
import android.app.Instrumentation
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.Intents.intending
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.test.espresso.intent.matcher.IntentMatchers.hasComponent
import androidx.test.espresso.intent.matcher.IntentMatchers.hasData
import androidx.test.espresso.intent.matcher.IntentMatchers.hasExtra
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.hamcrest.CoreMatchers.allOf
import org.hamcrest.CoreMatchers.anyOf
import org.hamcrest.CoreMatchers.anything
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

// Intents entre actividades y hacia otras aplicaciones, y comportamiento de la pantalla de repartidores
@RunWith(AndroidJUnit4::class)
class IntentsYActividadesTest {
    @get:Rule
    val cuenta = CuentaDePruebaRule()

    @get:Rule
    val rule = createEmptyComposeRule()

    private val contexto: Context = InstrumentationRegistry.getInstrumentation().targetContext

    @Before
    fun preparar() {
        InstrumentationRegistry.getInstrumentation().uiAutomation
            .grantRuntimePermission(contexto.packageName, "android.permission.POST_NOTIFICATIONS")
        AlmacenPedidos.reiniciar()
        Intents.init()
        // Las apps externas no se abren de verdad: el Intent se registra y se responde "OK"
        intending(anyOf(hasAction(Intent.ACTION_DIAL), hasAction(Intent.ACTION_VIEW), hasAction(Intent.ACTION_CHOOSER)))
            .respondWith(Instrumentation.ActivityResult(Activity.RESULT_OK, null))
    }

    @After
    fun limpiar() {
        Intents.release()
        AlmacenPedidos.reiniciar()
    }

    // Comprueba los Intents registrados sin esperar a que la ventana tenga foco (el Intent ya salió de la app)
    private fun intended(matcher: org.hamcrest.Matcher<Intent>) {
        val fin = System.currentTimeMillis() + 5_000
        while (Intents.getIntents().none { matcher.matches(it) }) {
            if (System.currentTimeMillis() > fin) throw AssertionError("No se envió el Intent esperado: $matcher")
            Thread.sleep(100)
        }
    }

    private fun esperarTexto(texto: String, substring: Boolean = false) {
        rule.waitUntil(20_000) { rule.onAllNodesWithText(texto, substring).fetchSemanticsNodes().isNotEmpty() }
    }

    // ---------------- Intent explícito ----------------
    @Test
    fun elMenuAbreRepartidoresConUnIntentExplicito() {
        ActivityScenario.launch(MainActivity::class.java).use {
            rule.iniciarSesion()
            esperarTexto("Ver menú")
            rule.onNodeWithContentDescription("Abrir menú").performClick()
            rule.onNodeWithText("Repartidores").performClick()
            intended(hasComponent(RepartidoresActivity::class.java.name))
            esperarTexto("Pedidos asignados: 0")
        }
    }

    @Test
    fun elIntentExplicitoLlevaElPedidoComoExtra() {
        val intent = RepartidoresActivity.intent(contexto, 42)
        assertEquals(RepartidoresActivity::class.java.name, intent.component?.className)
        assertEquals(42, intent.getIntExtra(RepartidoresActivity.EXTRA_PEDIDO, -1))
        assertEquals(false, RepartidoresActivity.intent(contexto).hasExtra(RepartidoresActivity.EXTRA_PEDIDO))
    }

    @Test
    fun repartidoresMuestraLosPedidosYPermiteAvanzar() {
        val pedido = pedidoDePrueba().also { AlmacenPedidos.pedidos.add(it) }
        ActivityScenario.launch(RepartidoresActivity::class.java).use {
            esperarTexto("#${pedido.numero} · Camila Rojas", substring = true)
            rule.onNodeWithText("Estado: En preparación").assertIsDisplayed()
            rule.onNodeWithText("Avanzar a 'Listo'").performClick()
            rule.onNodeWithText("Estado: Listo").assertIsDisplayed()
        }
        // El cambio hecho en esta actividad lo ve toda la app (mismo almacén de pedidos)
        assertEquals(EstadoPedido.LISTO, pedido.estado)
    }

    @Test
    fun abrirDesdeElAvisoDestacaLaTarjetaDelRepartidor() {
        val pedido = pedidoDePrueba().also { AlmacenPedidos.pedidos.add(it) }
        ActivityScenario.launch<RepartidoresActivity>(RepartidoresActivity.intent(contexto, pedido.numero)).use {
            esperarTexto("#${pedido.numero} · Camila Rojas", substring = true)
            rule.onNodeWithText(pedido.repartidor.nombre).assertIsDisplayed()
        }
    }

    @Test
    fun laFlechaCierraRepartidoresYVuelveAtras() {
        ActivityScenario.launch(RepartidoresActivity::class.java).use { escenario ->
            esperarTexto("Pedidos asignados: 0")
            rule.onNodeWithContentDescription("Volver atrás").performClick()
            rule.waitUntil(5_000) { escenario.state == androidx.lifecycle.Lifecycle.State.DESTROYED }
        }
    }

    // ---------------- Intents implícitos ----------------
    @Test
    fun llamarAbreElMarcadorConElTelefonoDelCliente() {
        AlmacenPedidos.pedidos.add(pedidoDePrueba())
        ActivityScenario.launch(RepartidoresActivity::class.java).use {
            esperarTexto("Llamar")
            rule.onNodeWithText("Llamar").performClick()
            intended(allOf(hasAction(Intent.ACTION_DIAL), hasData(Uri.parse("tel:+56912345678"))))
        }
    }

    @Test
    fun verEnMapaAbreLaDireccionDelCliente() {
        AlmacenPedidos.pedidos.add(pedidoDePrueba())
        ActivityScenario.launch(RepartidoresActivity::class.java).use {
            esperarTexto("Ver en mapa")
            rule.onNodeWithText("Ver en mapa").performClick()
            intended(allOf(hasAction(Intent.ACTION_VIEW), hasData(Uri.parse("geo:0,0?q=Av.%20Providencia%201234"))))
        }
    }

    @Test
    fun exportarCompartePorTextoPlano() {
        val pedido = pedidoDePrueba().also { AlmacenPedidos.pedidos.add(it) }
        ActivityScenario.launch(RepartidoresActivity::class.java).use {
            esperarTexto("Exportar")
            rule.onNodeWithText("Exportar").performClick()
            intended(
                allOf(
                    hasAction(Intent.ACTION_CHOOSER),
                    hasExtra(
                        org.hamcrest.CoreMatchers.equalTo(Intent.EXTRA_INTENT),
                        allOf(
                            hasAction(Intent.ACTION_SEND),
                            hasExtra(org.hamcrest.CoreMatchers.equalTo(Intent.EXTRA_TEXT), anything())
                        )
                    )
                )
            )
        }
        assertTrue(IntentsExternos.textoExportacion(AlmacenPedidos.pedidos).contains("#${pedido.numero}"))
    }

    @Test
    fun exportarSeDeshabilitaSinPedidos() {
        ActivityScenario.launch(RepartidoresActivity::class.java).use {
            esperarTexto("Exportar")
            rule.onNodeWithText("Exportar").assertIsNotEnabled()
        }
    }

    // ---------------- Adaptabilidad ----------------
    @Test
    fun enHorizontalLasTarjetasSeAcomodanEnVariasColumnas() {
        ActivityScenario.launch(RepartidoresActivity::class.java).use { escenario ->
            esperarTexto("Marcelo Guerra")
            escenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
            rule.waitUntil(10_000) {
                val n = rule.onAllNodesWithText("Gonzalo Espinosa").fetchSemanticsNodes()
                val m = rule.onAllNodesWithText("Marcelo Guerra").fetchSemanticsNodes()
                n.isNotEmpty() && m.isNotEmpty() && n.first().boundsInRoot.top == m.first().boundsInRoot.top
            }
            val a = rule.onAllNodesWithText("Marcelo Guerra").onFirst().fetchSemanticsNode().boundsInRoot
            val b = rule.onAllNodesWithText("Gonzalo Espinosa").onFirst().fetchSemanticsNode().boundsInRoot
            assertEquals("Misma fila", a.top, b.top, 1f)
            assertNotEquals("Columnas distintas", a.left, b.left)
            escenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
        }
    }
}
