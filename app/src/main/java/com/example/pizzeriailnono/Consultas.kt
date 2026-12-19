package com.example.pizzeriailnono

// Filtrado, búsqueda y ordenamiento de las listas. Son funciones puras, para poder probarlas sin la interfaz.

private fun String.contieneBusqueda(busqueda: String): Boolean =
    normalizado().contains(busqueda.normalizado())

// ---------- Clientes ----------
enum class FiltroClientes(val texto: String) { TODOS("Todos"), CON_PEDIDOS("Con pedidos"), SIN_PEDIDOS("Sin pedidos") }
enum class OrdenClientes(val texto: String) { NOMBRE("Nombre"), MAS_PEDIDOS("Más pedidos"), MAYOR_GASTO("Mayor gasto") }

fun consultarClientes(
    lista: List<ResumenCliente>, busqueda: String, filtro: FiltroClientes, orden: OrdenClientes
): List<ResumenCliente> {
    val filtrada = lista.filter { r ->
        val c = r.cliente
        val coincide = busqueda.isBlank() || listOf(c.nombre, c.correo, c.telefono, c.direccion).any { it.contieneBusqueda(busqueda) }
        coincide && when (filtro) {
            FiltroClientes.TODOS -> true
            FiltroClientes.CON_PEDIDOS -> r.pedidos > 0
            FiltroClientes.SIN_PEDIDOS -> r.pedidos == 0
        }
    }
    return when (orden) {
        OrdenClientes.NOMBRE -> filtrada.sortedBy { it.cliente.nombre.normalizado() }
        OrdenClientes.MAS_PEDIDOS -> filtrada.sortedWith(compareByDescending<ResumenCliente> { it.pedidos }.thenBy { it.cliente.nombre.normalizado() })
        OrdenClientes.MAYOR_GASTO -> filtrada.sortedWith(compareByDescending<ResumenCliente> { it.total }.thenBy { it.cliente.nombre.normalizado() })
    }
}

// ---------- Productos ----------
enum class FiltroProductos(val texto: String) { TODOS("Todas"), DISPONIBLES("Disponibles"), AGOTADAS("Agotadas") }
enum class OrdenProductos(val texto: String) { NOMBRE("Nombre"), PRECIO_ASC("Precio ↑"), PRECIO_DESC("Precio ↓"), STOCK("Más stock") }

fun consultarProductos(
    lista: List<Pizza>, busqueda: String, filtro: FiltroProductos, orden: OrdenProductos, unidadesEnStock: (Pizza) -> Int
): List<Pizza> {
    val filtrada = lista.filter { p ->
        val coincide = busqueda.isBlank() || p.nombre.contieneBusqueda(busqueda) ||
            p.receta.keys.any { it.contieneBusqueda(busqueda) }
        coincide && when (filtro) {
            FiltroProductos.TODOS -> true
            FiltroProductos.DISPONIBLES -> unidadesEnStock(p) > 0
            FiltroProductos.AGOTADAS -> unidadesEnStock(p) == 0
        }
    }
    return when (orden) {
        OrdenProductos.NOMBRE -> filtrada.sortedBy { it.nombre.normalizado() }
        OrdenProductos.PRECIO_ASC -> filtrada.sortedWith(compareBy<Pizza> { it.precio }.thenBy { it.nombre.normalizado() })
        OrdenProductos.PRECIO_DESC -> filtrada.sortedWith(compareByDescending<Pizza> { it.precio }.thenBy { it.nombre.normalizado() })
        OrdenProductos.STOCK -> filtrada.sortedWith(compareByDescending<Pizza> { unidadesEnStock(it) }.thenBy { it.nombre.normalizado() })
    }
}

// ---------- Pedidos ----------
enum class OrdenPedidos(val texto: String) { RECIENTES("Más recientes"), ANTIGUOS("Más antiguos"), MAYOR_TOTAL("Mayor total"), CLIENTE("Cliente") }

// estado = null no filtra por estado
fun consultarPedidos(
    lista: List<Pedido>, busqueda: String, estado: EstadoPedido?, orden: OrdenPedidos
): List<Pedido> {
    val filtrada = lista.filter { p ->
        val coincide = busqueda.isBlank() || p.cliente.nombre.contieneBusqueda(busqueda) ||
            p.detallePizzas.contieneBusqueda(busqueda) || busqueda.trim().removePrefix("#") == p.numero.toString()
        coincide && (estado == null || p.estado == estado)
    }
    return when (orden) {
        OrdenPedidos.RECIENTES -> filtrada.sortedByDescending { it.numero }
        OrdenPedidos.ANTIGUOS -> filtrada.sortedBy { it.numero }
        OrdenPedidos.MAYOR_TOTAL -> filtrada.sortedWith(compareByDescending<Pedido> { it.total }.thenBy { it.numero })
        OrdenPedidos.CLIENTE -> filtrada.sortedWith(compareBy<Pedido> { it.cliente.nombre.normalizado() }.thenBy { it.numero })
    }
}

// ---------- Actividad ----------
enum class OrdenActividad(val texto: String) { RECIENTES("Más recientes"), ANTIGUAS("Más antiguas") }

fun consultarActividad(
    lista: List<Actividad>, busqueda: String, tipo: TipoActividad?, soloUsuario: String?, orden: OrdenActividad
): List<Actividad> {
    val filtrada = lista.filter { a ->
        val coincide = busqueda.isBlank() || a.descripcion.contieneBusqueda(busqueda) || a.usuario.contieneBusqueda(busqueda)
        coincide && (tipo == null || a.tipo == tipo) && (soloUsuario == null || a.usuario.normalizado() == soloUsuario.normalizado())
    }
    return if (orden == OrdenActividad.RECIENTES) filtrada.sortedByDescending { it.id } else filtrada.sortedBy { it.id }
}

// ---------- Recetas escritas como texto ----------
// "Masa: 1, Mozzarella: 120" (separadas por coma o salto de línea). Devuelve la receta con los nombres
// tal como están en el inventario, o el motivo por el que no es válida.
fun parsearReceta(texto: String, ingredientesValidos: Collection<String>): Result<Map<String, Int>> = runCatching {
    val receta = LinkedHashMap<String, Int>()
    val lineas = texto.split(',', '\n', ';').map { it.trim() }.filter { it.isNotEmpty() }
    require(lineas.isNotEmpty()) { "Indica al menos un ingrediente, por ejemplo: Masa: 1, Mozzarella: 120." }
    for (linea in lineas) {
        val partes = linea.split(':', '=').map { it.trim() }
        require(partes.size == 2) { "'$linea' no tiene el formato Ingrediente: cantidad." }
        val ingrediente = ingredientesValidos.firstOrNull { it.normalizado() == partes[0].normalizado() }
            ?: throw IllegalArgumentException("El ingrediente '${partes[0]}' no existe en el inventario.")
        val cantidad = partes[1].toIntOrNull()
        require(cantidad != null && cantidad > 0) { "La cantidad de $ingrediente debe ser un entero mayor que 0." }
        require(ingrediente !in receta) { "El ingrediente $ingrediente está repetido." }
        receta[ingrediente] = cantidad
    }
    receta
}
