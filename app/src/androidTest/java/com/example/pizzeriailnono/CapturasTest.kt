package com.example.pizzeriailnono

import android.graphics.Bitmap
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import java.io.File

class CapturasTest {
    @get:Rule
    val cuenta = CuentaDePruebaRule()

    @get:Rule
    val rule = createEmptyComposeRule()

    private fun foto(nombre: String, texto: String) {
        rule.onNodeWithText(texto).assertIsDisplayed()
        rule.waitForIdle()
        val vista = (rule.onNodeWithText(texto).fetchSemanticsNode().root as ViewRootForTest).view
        val imagen = Bitmap.createBitmap(vista.width, vista.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { vista.draw(android.graphics.Canvas(imagen)) }
        val dir = File(InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")!!)
        File(dir, "$nombre.png").outputStream().use { imagen.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun esperar(texto: String) {
        rule.waitUntil(20_000) { rule.onAllNodesWithText(texto).fetchSemanticsNodes().isNotEmpty() }
        rule.waitForIdle()
    }

    @Test
    fun capturar() {
        PizzeriaViewModel.duracionCargaMs = 8_000
        try {
            ActivityScenario.launch(MainActivity::class.java).use {
                rule.iniciarSesion()
                esperar("Cargando datos…")
                foto("1_inicio", "Cargando datos…")
                esperar("Ver menú")
                val casos = listOf(
                    "Productos" to "Cargando productos…",
                    "Clientes" to "Generando resumen de clientes…",
                    "Pedidos" to "Generando resumen de pedidos…"
                )
                casos.forEachIndexed { i, (opcion, mensaje) ->
                    rule.onNodeWithContentDescription("Abrir menú").performClick()
                    rule.onNodeWithText(opcion).performClick()
                    foto("${i + 2}_$opcion", mensaje)
                    rule.onNodeWithContentDescription("Volver atrás").performClick()
                    esperar("Ver menú")
                }
            }
        } finally {
            PizzeriaViewModel.duracionCargaMs = DURACION_CARGA_MS
        }
    }

    // ---- Evidencias de los componentes nuevos: capturas de pantalla completa (incluye menús y notificaciones) ----
    private val instrumentacion = InstrumentationRegistry.getInstrumentation()

    private fun pantallaCompleta(nombre: String) {
        rule.waitForIdle()
        Thread.sleep(900)   // deja terminar las animaciones
        val imagen = instrumentacion.uiAutomation.takeScreenshot()
        val dir = File(InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")!!)
        File(dir, "$nombre.png").outputStream().use { imagen.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun evidenciasDeComponentes() {
        val ctx = instrumentacion.targetContext
        instrumentacion.uiAutomation.grantRuntimePermission(ctx.packageName, "android.permission.POST_NOTIFICATIONS")
        AlmacenPedidos.reiniciar()
        val camila = pedidoDePrueba("Camila Rojas", "Av. Providencia 1234").also { AlmacenPedidos.pedidos.add(it) }
        val luis = pedidoDePrueba("Luis Pérez", "Los Presidentes 5678", "Providencia").also { AlmacenPedidos.pedidos.add(it) }
        luis.avanzarEstado()

        ActivityScenario.launch(MainActivity::class.java).use {
            rule.iniciarSesion()
            esperar("Ver menú")
            pantallaCompleta("01_inicio")
            rule.onNodeWithContentDescription("Abrir menú").performClick()
            esperar("Repartidores")
            pantallaCompleta("02_menu_con_repartidores")
            rule.onNodeWithText("Pedidos").performClick()
            esperar("Ver en mapa")
            pantallaCompleta("03_pedidos_con_llamar_y_mapa")
            rule.onNode(androidx.compose.ui.test.hasScrollToNodeAction())
                .performScrollToNode(androidx.compose.ui.test.hasText("Exportar pedidos"))
            pantallaCompleta("03b_pedidos_exportar")
        }

        ActivityScenario.launch(RepartidoresActivity::class.java).use { escenario ->
            esperar("Gonzalo Espinosa")
            pantallaCompleta("04_repartidores_vertical")
            escenario.onActivity { it.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
            Thread.sleep(2500)   // espera a que termine el giro
            esperar("Gonzalo Espinosa")
            pantallaCompleta("06_repartidores_horizontal")
            escenario.onActivity { it.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
            Thread.sleep(2500)
            rule.onAllNodesWithText("Avanzar a 'En camino'")[0].performScrollTo().performClick()
            esperar("Estado: En camino")
            Thread.sleep(1500)
            comandoShell("cmd statusbar expand-notifications")
            Thread.sleep(2500)
            pantallaCompleta("05_notificacion_pedido_en_camino")
            comandoShell("cmd statusbar collapse")
            Thread.sleep(800)
            comandoShell("cmd statusbar collapse")
        }
        notificacionesLimpiar(ctx)
        AlmacenPedidos.reiniciar()
    }

    // Espera a que el comando termine leyendo su salida completa
    private fun comandoShell(comando: String) {
        android.os.ParcelFileDescriptor.AutoCloseInputStream(instrumentacion.uiAutomation.executeShellCommand(comando))
            .use { it.readBytes() }
    }

    private fun notificacionesLimpiar(ctx: android.content.Context) =
        ctx.getSystemService(android.app.NotificationManager::class.java).cancelAll()

    // ---- Recorrido completo con el flujo real de la app (sin pedidos precargados) ----
    private fun esperarParcial(texto: String) {
        rule.waitUntil(20_000) { rule.onAllNodesWithText(texto, substring = true).fetchSemanticsNodes().isNotEmpty() }
        rule.waitForIdle()
    }

    private fun salidaDe(comando: String): String =
        android.os.ParcelFileDescriptor.AutoCloseInputStream(instrumentacion.uiAutomation.executeShellCommand(comando))
            .use { it.readBytes().decodeToString() }

    private fun salida(nombre: String, contenido: String) {
        val dir = File(InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")!!)
        File(dir, nombre).writeText(contenido)
    }

    private fun desdeElMenu(opcion: String) {
        rule.onNodeWithContentDescription("Abrir menú").performClick()
        rule.onNodeWithText(opcion).performClick()
    }

    @Test
    fun recorridoCompleto() {
        val ctx = instrumentacion.targetContext
        val gestor = ctx.getSystemService(android.app.NotificationManager::class.java)
        instrumentacion.uiAutomation.grantRuntimePermission(ctx.packageName, "android.permission.POST_NOTIFICATIONS")
        AlmacenPedidos.reiniciar()
        gestor.cancelAll()

        ActivityScenario.launch(MainActivity::class.java).use {
            rule.iniciarSesion()
            esperar("Ver menú")
            pantallaCompleta("01_bienvenida")

            // ---- Pedido: datos del cliente ----
            rule.onNodeWithText("Ver menú").performClick()
            esperar("Nombre")
            pantallaCompleta("02_formulario_datos")
            rule.onNodeWithText("Nombre").performTextInput("Camila Rojas")
            rule.onNodeWithText("Dirección").performTextInput("Av. Providencia 1234")
            rule.onNodeWithText("Teléfono (9 dígitos)").performTextInput("912345678")
            rule.onNodeWithText("Correo electrónico").performTextInput("camila@correo.cl")
            rule.onNodeWithText("Seleccionar comuna").performScrollTo().performClick()
            rule.onNodeWithText("Providencia").performScrollTo().performClick()
            comandoShell("input keyevent 111")   // esconde el teclado
            rule.onNodeWithText("Continuar").performScrollTo().performClick()

            // ---- Pedido: menú, resumen y confirmación ----
            esperar("Elige tus pizzas")
            repeat(2) { rule.onAllNodesWithText("+")[0].performClick() }
            rule.onAllNodesWithText("+")[1].performClick()
            pantallaCompleta("03_menu_pizzas")
            rule.onNodeWithText("Ver resumen (3)").performClick()
            esperar("Resumen del pedido")
            pantallaCompleta("04_resumen_pedido")
            rule.onNodeWithText("Confirmar pedido").performClick()
            esperarParcial("¡Pedido confirmado!")
            pantallaCompleta("05_pedido_confirmado")

            // ---- Pedidos del día y Service ----
            rule.onNodeWithText("Ver pedidos del día").performScrollTo().performClick()
            esperar("Camila Rojas")
            pantallaCompleta("06_pedidos_en_preparacion")
            rule.onNodeWithText("Avanzar a 'Listo'").performClick()
            rule.onNodeWithText("Avanzar a 'En camino'").performClick()   // el servicio publica el aviso
            esperar("Estado: En camino")
            pantallaCompleta("07_pedido_en_camino")
            Thread.sleep(1500)
            comandoShell("cmd statusbar expand-notifications")
            Thread.sleep(2500)
            pantallaCompleta("08_service_notificacion")
            comandoShell("cmd statusbar collapse")
            Thread.sleep(1000)

            // ---- Segunda actividad (Intent explícito desde el menú) ----
            rule.onNode(androidx.compose.ui.test.hasScrollToNodeAction())
                .performScrollToNode(androidx.compose.ui.test.hasText("Inicio"))
            rule.onNodeWithText("Inicio").performClick()
            desdeElMenu("Repartidores")
            esperar("Pedidos asignados: 1")
            pantallaCompleta("09_activity_repartidores")
            instrumentacion.uiAutomation.setRotation(android.app.UiAutomation.ROTATION_FREEZE_90)
            Thread.sleep(2500)
            pantallaCompleta("09b_repartidores_horizontal")
            instrumentacion.uiAutomation.setRotation(android.app.UiAutomation.ROTATION_UNFREEZE)
            Thread.sleep(2000)
            rule.onNodeWithContentDescription("Volver atrás").performClick()
            esperar("Ver menú")

            // ---- Clientes y productos ----
            desdeElMenu("Clientes")
            esperarParcial("Clientes registrados: 1")
            pantallaCompleta("10_clientes")
            rule.onNodeWithContentDescription("Volver atrás").performClick()
            esperar("Ver menú")
            desdeElMenu("Productos")
            esperarParcial("Disponibles")
            pantallaCompleta("11_productos")
            rule.onNodeWithContentDescription("Volver atrás").performClick()
            esperar("Ver menú")

            // ---- Content Provider: consulta real mediante ContentResolver ----
            val consulta = StringBuilder("Consulta: ${PedidosProvider.URI_PEDIDOS}\n")
            ctx.contentResolver.query(PedidosProvider.URI_PEDIDOS, null, null, null, null)!!.use { c ->
                consulta.appendLine("Filas: ${c.count}")
                while (c.moveToNext()) {
                    c.columnNames.forEach { col -> consulta.appendLine("  $col = ${c.getString(c.getColumnIndexOrThrow(col))}") }
                }
            }
            salida("12_provider_consulta.txt", consulta.toString())

            // ---- Broadcast Receiver: el sistema avisa que se conectó a Wi-Fi ----
            // Un pedido más, aún en preparación, para que el aviso diga cuántos se sincronizan
            AlmacenPedidos.pedidos.add(pedidoDePrueba("Luis Pérez", "Los Presidentes 5678", "La Reina"))
            gestor.cancelAll()
            salidaDe("logcat -c")
            salidaDe("svc wifi disable")
            Thread.sleep(5000)
            salidaDe("svc wifi enable")
            val fin = System.currentTimeMillis() + 40_000
            while (gestor.activeNotifications.none { it.id == ConexionWifiReceiver.ID_AVISO } && System.currentTimeMillis() < fin) {
                Thread.sleep(500)
            }
            Thread.sleep(1000)
            comandoShell("cmd statusbar expand-notifications")
            Thread.sleep(2500)
            pantallaCompleta("13_receiver_wifi_notificacion")
            comandoShell("cmd statusbar collapse")
            salida("13_receiver_logcat.txt", salidaDe("logcat -d -s ConexionWifiReceiver:I"))
        }
        gestor.cancelAll()
        AlmacenPedidos.reiniciar()
    }
}
