package com.example.pizzeriailnono

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

// ---------------------------------------------------------------- Componentes compartidos
// Búsqueda, filtro y ordenamiento de una lista. Los filtros y órdenes se eligen por posición.
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BarraConsulta(
    busqueda: String,
    onBusqueda: (String) -> Unit,
    filtros: List<String>,
    filtroActual: Int,
    onFiltro: (Int) -> Unit,
    ordenes: List<String>,
    ordenActual: Int,
    onOrden: (Int) -> Unit,
    modifier: Modifier = Modifier,
    extra: @Composable () -> Unit = {}
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = busqueda, onValueChange = onBusqueda,
            label = { Text("Buscar") }, singleLine = true, modifier = Modifier.fillMaxWidth()
        )
        if (filtros.isNotEmpty()) {
            Text("Filtrar", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                filtros.forEachIndexed { i, texto ->
                    FilterChip(selected = i == filtroActual, onClick = { onFiltro(i) }, label = { Text(texto) })
                }
                extra()
            }
        }
        Text("Ordenar por", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ordenes.forEachIndexed { i, texto ->
                FilterChip(selected = i == ordenActual, onClick = { onOrden(i) }, label = { Text(texto) })
            }
        }
    }
}

@Composable
private fun DialogoConfirmar(titulo: String, texto: String, onConfirmar: () -> Unit, onCerrar: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text(titulo) },
        text = { Text(texto) },
        confirmButton = { Button(onClick = { onConfirmar(); onCerrar() }) { Text("Eliminar") } },
        dismissButton = { TextButton(onClick = onCerrar) { Text("Cancelar") } }
    )
}

@Composable
private fun Aviso(texto: String?) {
    if (texto != null) Text(texto, color = MaterialTheme.colorScheme.error)
}

// ---------------------------------------------------------------- Clientes: gestión + filtros
@Composable
fun ClientesScreen(vm: PizzeriaViewModel, modifier: Modifier = Modifier) {
    var busqueda by rememberSaveable { mutableStateOf("") }
    var filtro by rememberSaveable { mutableStateOf(0) }
    var orden by rememberSaveable { mutableStateOf(0) }
    var creando by remember { mutableStateOf(false) }
    var editando by remember { mutableStateOf<Cliente?>(null) }
    var borrando by remember { mutableStateOf<Cliente?>(null) }
    var aviso by remember { mutableStateOf<String?>(null) }

    val todos = vm.resumenClientes
    val clientes = consultarClientes(todos, busqueda, FiltroClientes.entries[filtro], OrdenClientes.entries[orden])

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Titulo("Clientes") }
        item { Button(onClick = { creando = true; aviso = null }) { Text("Nuevo cliente") } }
        item {
            BarraConsulta(
                busqueda, { busqueda = it },
                FiltroClientes.entries.map { it.texto }, filtro, { filtro = it },
                OrdenClientes.entries.map { it.texto }, orden, { orden = it }
            )
        }
        item { Aviso(aviso) }

        if (todos.isEmpty()) {
            item { Text("Aún no hay clientes registrados. Crea uno o se agregan al confirmar un pedido.") }
        } else {
            item { Text("Mostrando ${clientes.size} de ${todos.size} clientes", style = MaterialTheme.typography.labelLarge) }
            if (clientes.isEmpty()) item { Text("Ningún cliente coincide con la búsqueda.") }
        }
        items(clientes, key = { it.cliente.identificador }) { resumen ->
            val cliente = resumen.cliente
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(cliente.nombre, style = MaterialTheme.typography.titleMedium)
                    Text("Teléfono: ${cliente.telefono}", style = MaterialTheme.typography.bodySmall)
                    Text("Correo: ${cliente.correo}", style = MaterialTheme.typography.bodySmall)
                    Text("Dirección: ${cliente.direccion}", style = MaterialTheme.typography.bodySmall)
                    Text(
                        "Pedidos hoy: ${resumen.pedidos} · Total: ${resumen.total.comoMonto()}",
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { editando = cliente; aviso = null }) { Text("Editar") }
                        OutlinedButton(onClick = { borrando = cliente; aviso = null }) { Text("Eliminar") }
                    }
                }
            }
        }

        item { OutlinedButton(onClick = vm::volver) { Text("Inicio") } }
    }

    if (creando) DialogoCliente(vm, null) { creando = false }
    editando?.let { DialogoCliente(vm, it) { editando = null } }
    borrando?.let { cliente ->
        DialogoConfirmar(
            "Eliminar cliente", "¿Eliminar a '${cliente.nombre}'? Esta acción no se puede deshacer.",
            onConfirmar = { aviso = vm.eliminarCliente(cliente) }, onCerrar = { borrando = null }
        )
    }
}

@Composable
private fun DialogoCliente(vm: PizzeriaViewModel, original: Cliente?, onCerrar: () -> Unit) {
    var nombre by remember { mutableStateOf(original?.nombre.orEmpty()) }
    var direccion by remember { mutableStateOf(original?.direccion.orEmpty()) }
    var telefono by remember { mutableStateOf(original?.telefono.orEmpty()) }
    var correo by remember { mutableStateOf(original?.correo.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text(if (original == null) "Nuevo cliente" else "Editar cliente") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(nombre, { nombre = it }, label = { Text("Nombre") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(direccion, { direccion = it }, label = { Text("Dirección") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    telefono, { telefono = it }, label = { Text("Teléfono (9 dígitos)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    correo, { correo = it }, label = { Text("Correo electrónico") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.fillMaxWidth()
                )
                Aviso(error)
            }
        },
        confirmButton = {
            Button(onClick = {
                error = vm.guardarCliente(original, nombre, direccion, telefono, correo)
                if (error == null) onCerrar()
            }) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onCerrar) { Text("Cancelar") } }
    )
}

// ---------------------------------------------------------------- Productos: gestión + filtros + stock
@Composable
fun ProductosScreen(vm: PizzeriaViewModel, modifier: Modifier = Modifier) {
    var busqueda by rememberSaveable { mutableStateOf("") }
    var filtro by rememberSaveable { mutableStateOf(0) }
    var orden by rememberSaveable { mutableStateOf(0) }
    var creando by remember { mutableStateOf(false) }
    var editando by remember { mutableStateOf<Pizza?>(null) }
    var borrando by remember { mutableStateOf<Pizza?>(null) }
    var reabasteciendo by remember { mutableStateOf<String?>(null) }

    val pizzas = consultarProductos(
        vm.menu.toList(), busqueda, FiltroProductos.entries[filtro], OrdenProductos.entries[orden], vm::unidadesEnStock
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Titulo("Productos") }
        item { Button(onClick = { creando = true }) { Text("Nueva pizza") } }
        item {
            BarraConsulta(
                busqueda, { busqueda = it },
                FiltroProductos.entries.map { it.texto }, filtro, { filtro = it },
                OrdenProductos.entries.map { it.texto }, orden, { orden = it }
            )
        }
        item { Text("Mostrando ${pizzas.size} de ${vm.menu.size} productos", style = MaterialTheme.typography.labelLarge) }

        items(pizzas, key = { it.nombre }) { pizza ->
            val unidades = vm.unidadesEnStock(pizza)
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${pizza.nombre} · ${pizza.precio.comoMonto()}", style = MaterialTheme.typography.titleMedium)
                    Text("Ingredientes: ${pizza.receta.keys.joinToString(", ")}", style = MaterialTheme.typography.bodySmall)
                    Text(
                        if (unidades == 0) "AGOTADA" else "Disponibles: hasta $unidades",
                        color = if (unidades == 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { editando = pizza }) { Text("Editar") }
                        OutlinedButton(onClick = { borrando = pizza }) { Text("Eliminar") }
                    }
                }
            }
        }

        item { TarjetaStock(vm, onReabastecer = { reabasteciendo = it }) }
        item { OutlinedButton(onClick = vm::volver) { Text("Inicio") } }
    }

    if (creando) DialogoPizza(vm, null) { creando = false }
    editando?.let { DialogoPizza(vm, it) { editando = null } }
    borrando?.let { pizza ->
        DialogoConfirmar(
            "Eliminar producto", "¿Eliminar '${pizza.nombre}' del menú? Los pedidos ya hechos no cambian.",
            onConfirmar = { vm.eliminarPizza(pizza) }, onCerrar = { borrando = null }
        )
    }
    reabasteciendo?.let { DialogoReabastecer(vm, it) { reabasteciendo = null } }
}

@Composable
private fun DialogoPizza(vm: PizzeriaViewModel, original: Pizza?, onCerrar: () -> Unit) {
    var nombre by remember { mutableStateOf(original?.nombre.orEmpty()) }
    var precio by remember { mutableStateOf(original?.precio?.toString().orEmpty()) }
    var receta by remember { mutableStateOf(original?.receta?.entries?.joinToString("\n") { "${it.key}: ${it.value}" }.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text(if (original == null) "Nueva pizza" else "Editar pizza") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(nombre, { nombre = it }, label = { Text("Nombre") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    precio, { precio = it }, label = { Text("Precio (pesos)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    receta, { receta = it }, label = { Text("Receta (Ingrediente: cantidad)") },
                    supportingText = { Text("Disponibles: ${vm.ingredientes.joinToString(", ")}") },
                    modifier = Modifier.fillMaxWidth()
                )
                Aviso(error)
            }
        },
        confirmButton = {
            Button(onClick = {
                error = vm.guardarPizza(original, nombre, precio, receta)
                if (error == null) onCerrar()
            }) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onCerrar) { Text("Cancelar") } }
    )
}

@Composable
private fun DialogoReabastecer(vm: PizzeriaViewModel, ingrediente: String, onCerrar: () -> Unit) {
    var cantidad by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text("Reabastecer $ingrediente") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    cantidad, { cantidad = it }, label = { Text("Cantidad a agregar (${vm.inventario.unidadDe(ingrediente)})") },
                    singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                Aviso(error)
            }
        },
        confirmButton = {
            Button(onClick = {
                error = vm.reabastecer(ingrediente, cantidad)
                if (error == null) onCerrar()
            }) { Text("Agregar") }
        },
        dismissButton = { TextButton(onClick = onCerrar) { Text("Cancelar") } }
    )
}

// ---------------------------------------------------------------- Registro de actividades
@Composable
fun ActividadScreen(vm: PizzeriaViewModel, modifier: Modifier = Modifier) {
    var busqueda by rememberSaveable { mutableStateOf("") }
    var filtro by rememberSaveable { mutableStateOf(0) }   // 0 = todos los tipos
    var orden by rememberSaveable { mutableStateOf(0) }
    var soloMias by rememberSaveable { mutableStateOf(false) }

    val tipos = TipoActividad.entries
    val actividades = consultarActividad(
        RegistroActividad.entradas.toList(), busqueda,
        tipos.getOrNull(filtro - 1), if (soloMias) RegistroActividad.usuario else null, OrdenActividad.entries[orden]
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Titulo("Registro de actividades") }
        item {
            BarraConsulta(
                busqueda, { busqueda = it },
                listOf("Todas") + tipos.map { it.texto }, filtro, { filtro = it },
                OrdenActividad.entries.map { it.texto }, orden, { orden = it },
                extra = {
                    FilterChip(selected = soloMias, onClick = { soloMias = !soloMias }, label = { Text("Solo mis acciones") })
                }
            )
        }
        item { Text("Mostrando ${actividades.size} de ${RegistroActividad.entradas.size} registros", style = MaterialTheme.typography.labelLarge) }
        if (actividades.isEmpty()) item { Text("No hay actividad que coincida.") }

        items(actividades, key = { it.id }) { a ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("${a.momento.comoFechaHora()} · ${a.tipo.texto} · ${a.usuario}", style = MaterialTheme.typography.labelMedium)
                    Text(a.descripcion, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        item { OutlinedButton(onClick = vm::volver) { Text("Inicio") } }
    }
}

// ---------------------------------------------------------------- Consulta de datos del cliente
@Composable
fun ConsultaScreen(vm: PizzeriaViewModel, modifier: Modifier = Modifier) {
    val cliente = vm.clienteConsultado
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Titulo("Consulta tus datos")
        if (cliente == null) {
            Text("Ingresa el correo y el teléfono con los que hiciste tu pedido para ver tus datos y el estado de tus pedidos.")
            OutlinedTextField(
                vm.consultaCorreo, { vm.consultaCorreo = it }, label = { Text("Correo electrónico") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                vm.consultaTelefono, { vm.consultaTelefono = it }, label = { Text("Teléfono") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth()
            )
            Aviso(vm.errorConsulta)
            Button(onClick = vm::consultarDatos, modifier = Modifier.fillMaxWidth()) { Text("Consultar") }
        } else {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(cliente.nombre, style = MaterialTheme.typography.titleMedium)
                    Text("Teléfono: ${cliente.telefono}")
                    Text("Correo: ${cliente.correo}")
                    Text("Dirección: ${cliente.direccion}")
                }
            }
            val pedidos = vm.pedidosDeConsulta()
            Text("Tus pedidos de hoy (${pedidos.size})", style = MaterialTheme.typography.titleMedium)
            if (pedidos.isEmpty()) Text("No tienes pedidos registrados hoy.")
            pedidos.forEach { pedido ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Pedido #${pedido.numero}", fontWeight = FontWeight.Bold)
                        Text(pedido.detallePizzas)
                        Text("Total: ${pedido.total.comoMonto()} · Entrega: ${pedido.repartidor.nombre}", style = MaterialTheme.typography.bodySmall)
                        Text("Estado: ${vm.estadoDe(pedido).texto}", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        OutlinedButton(onClick = vm::volver, modifier = Modifier.fillMaxWidth()) { Text(if (cliente == null) "Inicio" else "Salir") }
    }
}

// Stock de ingredientes; con onReabastecer cada ingrediente muestra el botón para agregar existencias
@Composable
fun TarjetaStock(vm: PizzeriaViewModel, onReabastecer: ((String) -> Unit)? = null) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Stock restante", style = MaterialTheme.typography.titleMedium)
            for (s in vm.estadoStockActual()) {
                val unidad = vm.inventario.unidadDe(s.ingrediente)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Text(
                        "${s.ingrediente}: ${s.disponible} de ${s.inicial} $unidad" + if (s.bajo) "  ¡STOCK BAJO!" else "",
                        color = if (s.bajo) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    if (onReabastecer != null) TextButton(onClick = { onReabastecer(s.ingrediente) }) { Text("Reabastecer") }
                }
            }
        }
    }
}
