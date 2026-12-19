package com.example.pizzeriailnono

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GestionTest {
    private val receta = mapOf("Masa" to 1)
    private val ana = Cliente("Ana Pérez", "Calle 1", "+56 (911) 111-111", "ana@correo.cl")
    private val beto = Cliente("Beto Díaz", "Calle 2", "+56 (922) 222-222", "beto@correo.cl")
    private val resumenes = listOf(ResumenCliente(ana, 0, 0), ResumenCliente(beto, 3, 30000))

    @Test fun clientesFiltranBuscanYOrdenan() {
        assertEquals(listOf(beto), consultarClientes(resumenes, "", FiltroClientes.CON_PEDIDOS, OrdenClientes.NOMBRE).map { it.cliente })
        assertEquals(listOf(ana), consultarClientes(resumenes, "PEREZ", FiltroClientes.TODOS, OrdenClientes.NOMBRE).map { it.cliente })
        assertEquals(listOf(beto, ana), consultarClientes(resumenes, "", FiltroClientes.TODOS, OrdenClientes.MAYOR_GASTO).map { it.cliente })
    }

    @Test fun productosFiltranPorStockYOrdenanPorPrecio() {
        val a = Pizza("Alfa", 12000, receta); val b = Pizza("Beta", 9000, receta)
        val stock = { p: Pizza -> if (p == a) 0 else 5 }
        assertEquals(listOf(b), consultarProductos(listOf(a, b), "", FiltroProductos.DISPONIBLES, OrdenProductos.NOMBRE, stock))
        assertEquals(listOf(a), consultarProductos(listOf(a, b), "", FiltroProductos.AGOTADAS, OrdenProductos.NOMBRE, stock))
        assertEquals(listOf(b, a), consultarProductos(listOf(a, b), "", FiltroProductos.TODOS, OrdenProductos.PRECIO_ASC, stock))
    }

    @Test fun pedidosFiltranPorEstadoYOrdenan() {
        val rep = Repartidor("Pablo", listOf("Macul"))
        val p1 = Pedido(ana, listOf(ItemPedido(Pizza("Alfa", 10000, receta), 1)), rep)
        val p2 = Pedido(beto, listOf(ItemPedido(Pizza("Alfa", 10000, receta), 3)), rep)
        p2.avanzarEstado()
        val lista = listOf(p1, p2)
        assertEquals(listOf(p2), consultarPedidos(lista, "", EstadoPedido.LISTO, OrdenPedidos.RECIENTES))
        assertEquals(listOf(p2, p1), consultarPedidos(lista, "", null, OrdenPedidos.MAYOR_TOTAL))
        assertEquals(listOf(p1), consultarPedidos(lista, "ana", null, OrdenPedidos.RECIENTES))
    }

    @Test fun actividadFiltraPorTipoYUsuario() {
        val l = listOf(
            Actividad(1, 0, TipoActividad.SESION, "admin", "Inicio de sesión."),
            Actividad(2, 0, TipoActividad.PEDIDO, "otro", "Pedido #1"),
            Actividad(3, 0, TipoActividad.PEDIDO, "admin", "Pedido #2")
        )
        assertEquals(listOf(3, 2), consultarActividad(l, "", TipoActividad.PEDIDO, null, OrdenActividad.RECIENTES).map { it.id })
        assertEquals(listOf(1, 3), consultarActividad(l, "", null, "ADMIN", OrdenActividad.ANTIGUAS).map { it.id })
    }

    @Test fun recetaSeValidaContraElInventario() {
        val validos = listOf("Masa", "Mozzarella")
        assertEquals(mapOf("Masa" to 1, "Mozzarella" to 120), parsearReceta("masa: 1, MOZZARELLA = 120", validos).getOrThrow())
        assertTrue(parsearReceta("Piña: 2", validos).isFailure)
        assertTrue(parsearReceta("Masa: 0", validos).isFailure)
        assertTrue(parsearReceta("Masa: 1, Masa: 2", validos).isFailure)
        assertTrue(parsearReceta("", validos).isFailure)
    }

    @Test fun registroPermiteEliminar() {
        val r = Registro<Cliente>()
        r.registrar(ana)
        assertTrue(ana in r)
        assertTrue(r.eliminar(ana))
        assertFalse(r.eliminar(ana))
        assertEquals(0, r.cantidad)
    }

    @Test fun alertasDeStockAvisanUnaVezPorCondicion() {
        val motor = MotorAlertas()
        val bajo = listOf(StockIngrediente("Masa", 3, 20), StockIngrediente("Tomate", 0, 100), StockIngrediente("Sal", 90, 100))
        val primeras = motor.evaluar(ReglasAlertas.stock(bajo) { "g" })
        assertEquals(listOf(Severidad.CRITICA, Severidad.ADVERTENCIA), motor.activas.map { it.severidad })
        assertEquals(2, primeras.size)
        assertTrue(motor.evaluar(ReglasAlertas.stock(bajo) { "g" }).isEmpty())          // sigue igual: no repite
        motor.evaluar(ReglasAlertas.stock(listOf(StockIngrediente("Masa", 20, 20)), { "g" }))   // se repone
        assertEquals(1, motor.evaluar(ReglasAlertas.stock(bajo) { "g" }).count { it.clave.startsWith("stock:Masa") })  // vuelve a avisar
    }

    @Test fun pedidoAtrasadoSoloTrasElTiempoPrometido() {
        val rep = Repartidor("Pablo", listOf("Macul"))
        val p = Pedido(ana, listOf(ItemPedido(Pizza("Alfa", 10000, receta), 1)), rep, creadoEn = 0)
        assertTrue(ReglasAlertas.pedidosAtrasados(listOf(p), 39 * 60_000L).isEmpty())
        assertEquals(1, ReglasAlertas.pedidosAtrasados(listOf(p), 41 * 60_000L).size)
        p.avanzarEstado(); p.avanzarEstado()   // sale a reparto
        assertTrue(ReglasAlertas.pedidosAtrasados(listOf(p), 90 * 60_000L).isEmpty())
    }

    @Test fun bitacoraConservaSoloLasUltimas() {
        RegistroActividad.reiniciar()
        repeat(RegistroActividad.MAXIMO + 5) { RegistroActividad.registrar(TipoActividad.CLIENTE, "n$it") }
        assertEquals(RegistroActividad.MAXIMO, RegistroActividad.entradas.size)
        assertEquals("n5", RegistroActividad.entradas.first().descripcion)
        RegistroActividad.reiniciar()
    }
}
