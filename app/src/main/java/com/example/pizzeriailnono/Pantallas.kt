package com.example.pizzeriailnono

import androidx.activity.compose.BackHandler
import android.Manifest
import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.example.pizzeriailnono.ui.theme.PizzeriaIlNonoTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import java.time.LocalDate

@Composable
fun PizzeriaApp(vm: PizzeriaViewModel, auth: AuthViewModel) {
    val actividad = LocalActivity.current
    var cerrando by remember { mutableStateOf(false) }

    // El botón "atrás" del teléfono retrocede un paso en lugar de cerrar la app
    BackHandler(enabled = vm.pantalla != Pantalla.BIENVENIDA) { vm.volver() }

    // En la pantalla principal, "atrás" cierra con Fade Out. La app pasa a segundo plano sin destruirse,
    // para no perder los pedidos del día.
    BackHandler(enabled = vm.pantalla == Pantalla.BIENVENIDA) { cerrando = true }
    val appVisible = remember { MutableTransitionState(true) }
    appVisible.targetState = !cerrando
    LaunchedEffect(cerrando) {
        if (cerrando) {
            // Espera a que el Fade Out termine de verdad, también si el teléfono cambia la velocidad de las animaciones
            snapshotFlow { appVisible.currentState }.first { visible -> !visible }
            if (actividad?.moveTaskToBack(true) != true) cerrando = false
        }
    }
    // Alertas automáticas (stock bajo, pedidos atrasados): se revisan al iniciar sesión, al cambiar los datos
    // y cada cierto tiempo mientras la app esté abierta
    val contexto = LocalContext.current
    val pedirPermisoAvisos = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(auth.sesionIniciada) {
        if (auth.sesionIniciada && !Notificaciones.permisoConcedido(contexto) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pedirPermisoAvisos.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    LaunchedEffect(auth.sesionIniciada, vm.cambios) {
        if (!auth.sesionIniciada) return@LaunchedEffect
        while (true) {
            vm.revisarAlertas(contexto)
            delay(INTERVALO_ALERTAS_MS)
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { cerrando = false }   // al volver, reaparece con Fade In

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        AnimatedVisibility(visibleState = appVisible, enter = entradaSuave, exit = salidaSuave) {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                topBar = {
                    BarraSuperior(
                        sesionIniciada = auth.sesionIniciada,
                        enInicio = vm.pantalla == Pantalla.BIENVENIDA,
                        menuHabilitado = vm.carga == null,
                        onVolver = vm::volver,
                        onElegir = vm::irA,
                        onRepartidores = { actividad?.startActivity(RepartidoresActivity.intent(actividad)) },
                        onCerrarSesion = {
                            vm.cancelarPedido()   // no deja datos de un cliente a medio pedido a la vista
                            auth.cerrarSesion()
                        }
                    )
                }
            ) { innerPadding ->
                if (auth.sesionIniciada) {
                    ContenidoPantallas(vm, Modifier.padding(innerPadding))
                } else {
                    AuthScreen(auth, Modifier.padding(innerPadding))
                }
            }
        }
    }
}

private val ANCHO_MAXIMO_CONTENIDO = 600.dp
private const val INTERVALO_ALERTAS_MS = 30_000L

// Cada pantalla tiene su AnimatedVisibility: al cambiar, una hace Fade Out y la otra Fade In.
// Mientras hay una carga en curso se oculta el contenido y se muestra el indicador de progreso.
@Composable
private fun ContenidoPantallas(vm: PizzeriaViewModel, modifier: Modifier) {
    Box(modifier.fillMaxSize()) {
        Pantalla.entries.forEach { destino ->
            val visible = vm.pantalla == destino && vm.carga == null
            // La primera vez, el inicio no se desvanece como bloque: sus elementos aparecen uno a uno
            val presentacion = destino == Pantalla.BIENVENIDA && !vm.inicioPresentado
            AnimatedVisibility(
                visible = visible,
                enter = if (presentacion) EnterTransition.None else entradaSuave,
                exit = salidaSuave
            ) {
                Box(Modifier.fillMaxSize().bloquearToques(!visible), contentAlignment = Alignment.TopCenter) {
                    // En tablets el contenido queda centrado, en vez de estirarse a todo el ancho
                    Box(Modifier.widthIn(max = ANCHO_MAXIMO_CONTENIDO).fillMaxSize()) {
                        when (destino) {
                            Pantalla.BIENVENIDA -> BienvenidaScreen(
                                hayStock = vm.hayStock,
                                pedidosHoy = vm.pedidosDelDia.size,
                                onHacerPedido = vm::iniciarPedido,
                                onVerPedidos = { vm.irA(Pantalla.PEDIDOS) },
                                alertas = vm.alertas,
                                onConsultar = { vm.irA(Pantalla.CONSULTA) },
                                presentar = !vm.inicioPresentado,
                                onPresentado = vm::marcarInicioPresentado
                            )
                            Pantalla.DATOS -> DatosScreen(vm, Modifier)
                            Pantalla.MENU -> MenuScreen(vm, Modifier)
                            Pantalla.RESUMEN -> ResumenScreen(vm, Modifier)
                            Pantalla.CONFIRMADO -> ConfirmadoScreen(vm, Modifier)
                            Pantalla.PEDIDOS -> PedidosScreen(vm, Modifier)
                            Pantalla.CLIENTES -> ClientesScreen(vm)
                            Pantalla.PRODUCTOS -> ProductosScreen(vm)
                            Pantalla.ACTIVIDAD -> ActividadScreen(vm)
                            Pantalla.CONSULTA -> ConsultaScreen(vm)
                        }
                    }
                }
            }
        }
        IndicadorProgreso(vm.carga, Modifier.align(Alignment.Center))
    }
}

@Composable
fun Titulo(texto: String) {
    Text(
        texto,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.secondary
    )
}

// Mensaje de error que aparece y desaparece con transición; null lo oculta
@Composable
private fun MensajeError(texto: String?, modifier: Modifier = Modifier) {
    val mensaje = recordarUltimo(texto)
    AnimatedVisibility(visible = texto != null, enter = entradaMensaje, exit = salidaMensaje) {
        Text(mensaje.orEmpty(), color = MaterialTheme.colorScheme.error, modifier = modifier)
    }
}

// ---------------------------------------------------------------- Bienvenida
@Composable
fun BienvenidaScreen(
    modifier: Modifier = Modifier,
    hayStock: Boolean = true,
    pedidosHoy: Int = 0,
    onHacerPedido: () -> Unit = {},
    onVerPedidos: () -> Unit = {},
    alertas: List<Alerta> = emptyList(),
    onConsultar: () -> Unit = {},
    presentar: Boolean = false,
    onPresentado: () -> Unit = {}
) {
    // Se decide al entrar y no cambia mientras la pantalla está visible
    val animar = remember { presentar }
    if (animar) LaunchedEffect(Unit) { onPresentado() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())   // en horizontal o con letra grande no se corta nada
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AparicionGradual(orden = 0, animar) {
            Text(
                text = stringResource(R.string.bienvenida_titulo),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.secondary,
                textAlign = TextAlign.Center
            )
        }
        Spacer(Modifier.height(8.dp))
        AparicionGradual(orden = 1, animar) {
            Text(
                text = stringResource(R.string.bienvenida_subtitulo),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center
            )
        }
        Spacer(Modifier.height(24.dp))
        AparicionGradual(orden = 2, animar) {
            Button(onClick = onHacerPedido, enabled = hayStock) {
                Text(stringResource(R.string.ver_menu))
            }
        }
        MensajeError(
            if (hayStock) null else "Lo sentimos, nos quedamos sin ingredientes por hoy.",
            Modifier.padding(top = 8.dp)
        )
        Spacer(Modifier.height(12.dp))
        AparicionGradual(orden = 3, animar) {
            OutlinedButton(onClick = onVerPedidos) { Text("Pedidos del día ($pedidosHoy)") }
        }
        Spacer(Modifier.height(8.dp))
        AparicionGradual(orden = 4, animar) {
            OutlinedButton(onClick = onConsultar) { Text("Consultar mis datos") }
        }
        if (alertas.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            TarjetaAlertas(alertas)
        }
    }
}

@Composable
private fun TarjetaAlertas(alertas: List<Alerta>) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Alertas (${alertas.size})", style = MaterialTheme.typography.titleMedium)
            alertas.forEach { alerta ->
                Text(
                    alerta.titulo, fontWeight = FontWeight.Bold,
                    color = if (alerta.severidad == Severidad.CRITICA) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary
                )
                Text(alerta.texto, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

// ---------------------------------------------------------------- Paso 1: datos
@Composable
private fun DatosScreen(vm: PizzeriaViewModel, modifier: Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Titulo("Tus datos")
        Text("Paso 1 de 3", style = MaterialTheme.typography.labelLarge)

        OutlinedTextField(
            value = vm.nombre, onValueChange = { vm.nombre = it },
            label = { Text("Nombre") }, singleLine = true, colors = coloresCampo(), modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = vm.direccion, onValueChange = { vm.direccion = it },
            label = { Text("Dirección") }, singleLine = true, colors = coloresCampo(), modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = vm.telefono, onValueChange = { vm.telefono = it },
            label = { Text("Teléfono (9 dígitos)") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), colors = coloresCampo(),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = vm.correo, onValueChange = { vm.correo = it },
            label = { Text("Correo electrónico") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), colors = coloresCampo(),
            modifier = Modifier.fillMaxWidth()
        )

        Text("Solo repartimos en Santiago. Elige tu comuna:", style = MaterialTheme.typography.bodyMedium)
        SelectorComuna(vm)

        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = vm.quiereNotificaciones, onCheckedChange = { vm.quiereNotificaciones = it })
            Text("Quiero recibir notificaciones del estado de mi pedido por correo")
        }
        OutlinedTextField(
            value = vm.notas, onValueChange = { vm.notas = it },
            label = { Text("Notas para tu pedido (opcional)") }, colors = coloresCampo(), modifier = Modifier.fillMaxWidth()
        )

        MensajeError(vm.errorDatos)

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = vm::volver) { Text("Volver") }
            Button(onClick = vm::continuarDatos) { Text("Continuar") }
        }
    }
}

// Campos blancos que resaltan sobre el fondo. El campo activo se marca en azul,
// para que no se confunda con un error
@Composable
private fun coloresCampo() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    focusedBorderColor = MaterialTheme.colorScheme.secondary,
    focusedLabelColor = MaterialTheme.colorScheme.secondary,
    cursorColor = MaterialTheme.colorScheme.secondary
)

@Composable
private fun SelectorComuna(vm: PizzeriaViewModel) {
    var abierto by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { abierto = true }, modifier = Modifier.fillMaxWidth()) {
            Text(vm.comuna ?: "Seleccionar comuna")
        }
        DropdownMenu(expanded = abierto, onDismissRequest = { abierto = false }) {
            vm.comunas.forEach { comuna ->
                DropdownMenuItem(
                    text = { Text(comuna) },
                    onClick = { vm.comuna = comuna; abierto = false }
                )
            }
        }
    }
}

// ---------------------------------------------------------------- Paso 2: menú
@Composable
private fun MenuScreen(vm: PizzeriaViewModel, modifier: Modifier) {
    Column(modifier = modifier.fillMaxSize()) {
        // El encabezado se desplaza con la lista: en horizontal quedaba sin espacio para las pizzas
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Titulo("Elige tus pizzas")
                    Text("Paso 2 de 3 · Entrega: ${vm.nombreRepartidor ?: "-"}", style = MaterialTheme.typography.labelLarge)
                    Text(vm.mensajeDescuento(), color = MaterialTheme.colorScheme.primary)
                }
            }
            items(vm.menu, key = { it.nombre }) { pizza -> TarjetaPizza(vm, pizza) }
        }

        Column(Modifier.padding(horizontal = 24.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MensajeError(vm.errorMenu)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = vm::volver) { Text("Volver") }
                Button(onClick = vm::irAResumen) { Text("Ver resumen (${vm.totalPizzas})") }
            }
        }
    }
}

@Composable
private fun TarjetaPizza(vm: PizzeriaViewModel, pizza: Pizza) {
    val disponibles = vm.disponibles(pizza)
    val cantidad = vm.cantidadDe(pizza)
    val agotada = disponibles == 0 && cantidad == 0

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("${pizza.nombre} · ${pizza.precio.comoMonto()}", style = MaterialTheme.typography.titleMedium)
            Text("Ingredientes: ${pizza.receta.keys.joinToString(", ")}", style = MaterialTheme.typography.bodySmall)
            Text(
                if (agotada) "AGOTADA" else "Disponibles: hasta ${disponibles + cantidad}",
                color = if (agotada) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.bodySmall
            )
            if (Promociones.esPromocionable(pizza) && Promociones.enPeriodo(LocalDate.now())) {
                Text(
                    "Promoción vigente: ${Promociones.descuentoDe(pizza)}% de descuento (hasta el ${Promociones.PERIODO.endInclusive})",
                    color = MaterialTheme.colorScheme.tertiary, style = MaterialTheme.typography.bodySmall
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End
            ) {
                OutlinedButton(onClick = { vm.quitar(pizza) }, enabled = cantidad > 0) { Text("−") }
                Text("$cantidad", modifier = Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.titleMedium)
                Button(onClick = { vm.agregar(pizza) }, enabled = vm.puedeAgregar(pizza)) { Text("+") }
            }
        }
    }
}

// ---------------------------------------------------------------- Paso 3: resumen
@Composable
private fun ResumenScreen(vm: PizzeriaViewModel, modifier: Modifier) {
    // Al confirmar o cancelar se borra el borrador: se conserva para que no cambie durante el Fade Out
    val pedido = recordarUltimo(vm.pedidoBorrador())
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Titulo("Resumen del pedido")
        Text("Paso 3 de 3 · aún no confirmado", style = MaterialTheme.typography.labelLarge)
        if (pedido == null) {
            Text("No hay pizzas en el pedido.")
        } else {
            Card(Modifier.fillMaxWidth()) {
                Text(pedido.resumen(), fontFamily = FontFamily.Monospace, modifier = Modifier.padding(16.dp), style = MaterialTheme.typography.bodySmall)
            }
            if (pedido.correoNotificaciones != null) {
                Text("Recibirás notificaciones en ${pedido.correoNotificaciones}.")
            }
        }
        Button(onClick = vm::confirmar, enabled = pedido != null, modifier = Modifier.fillMaxWidth()) { Text("Confirmar pedido") }
        OutlinedButton(onClick = vm::volver, modifier = Modifier.fillMaxWidth()) { Text("Editar pizzas") }
        OutlinedButton(onClick = vm::cancelarPedido, modifier = Modifier.fillMaxWidth()) { Text("Cancelar pedido") }
    }
}

// ---------------------------------------------------------------- Confirmación
@Composable
private fun ConfirmadoScreen(vm: PizzeriaViewModel, modifier: Modifier) {
    val pedido = vm.ultimoPedido
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Titulo("¡Pedido confirmado! 🍕")
        if (pedido != null) {
            Card(Modifier.fillMaxWidth()) {
                Text(pedido.resumen(), fontFamily = FontFamily.Monospace, modifier = Modifier.padding(16.dp), style = MaterialTheme.typography.bodySmall)
            }
        }
        vm.mensajeNotificacion?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
        Text("Te garantizamos que tu pedido llegará en menos de 40 minutos. ¡Muchas gracias por preferirnos!")
        Button(onClick = vm::iniciarPedido, enabled = vm.hayStock, modifier = Modifier.fillMaxWidth()) { Text("Atender otro cliente") }
        OutlinedButton(onClick = { vm.irA(Pantalla.PEDIDOS) }, modifier = Modifier.fillMaxWidth()) { Text("Ver pedidos del día") }
        OutlinedButton(onClick = { vm.irA(Pantalla.BIENVENIDA) }, modifier = Modifier.fillMaxWidth()) { Text("Inicio") }
    }
}

// ---------------------------------------------------------------- Pedidos del día + reporte
@Composable
private fun PedidosScreen(vm: PizzeriaViewModel, modifier: Modifier) {
    var busqueda by rememberSaveable { mutableStateOf("") }
    var filtro by rememberSaveable { mutableStateOf(0) }   // 0 = todos los estados
    var orden by rememberSaveable { mutableStateOf(0) }
    val estados = EstadoPedido.entries
    vm.cambios   // vuelve a filtrar cuando un pedido cambia de estado
    val pedidos = vm.pedidosDelDia
    val visibles = consultarPedidos(pedidos.toList(), busqueda, estados.getOrNull(filtro - 1), OrdenPedidos.entries[orden])
    val avanzar = rememberAvanzador { pedido, contexto -> vm.avanzarEstado(pedido, contexto) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Titulo("Pedidos del día") }
        item {
            BarraConsulta(
                busqueda, { busqueda = it },
                listOf("Todos") + estados.map { it.texto }, filtro, { filtro = it },
                OrdenPedidos.entries.map { it.texto }, orden, { orden = it }
            )
        }
        vm.mensajeNotificacion?.let { mensaje -> item { Text(mensaje, color = MaterialTheme.colorScheme.primary) } }

        if (pedidos.isEmpty()) {
            item { Text("No se registraron pedidos hoy.") }
        } else {
            item { Text("Mostrando ${visibles.size} de ${pedidos.size} pedidos", style = MaterialTheme.typography.labelLarge) }
        }
        items(visibles, key = { it.numero }) { pedido ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(pedido.cliente.nombre, style = MaterialTheme.typography.titleMedium)
                    Text(pedido.detallePizzas)
                    val total = remember(pedido) { pedido.total.comoMonto() }   // el monto no cambia
                    Text("Total: $total · Entrega: ${pedido.repartidor.nombre}", style = MaterialTheme.typography.bodySmall)
                    Text("Notas: ${pedido.notasTexto}", style = MaterialTheme.typography.bodySmall)
                    val estado = vm.estadoDe(pedido)
                    Text("Estado: ${estado.texto}", fontWeight = FontWeight.Bold)
                    val siguiente = estado.siguiente()
                    if (siguiente != null) {
                        Button(onClick = { avanzar(pedido) }) { Text("Avanzar a '${siguiente.texto}'") }
                    }
                    AccionesContacto(pedido)
                }
            }
        }

        if (pedidos.isNotEmpty()) {
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Totales del día", style = MaterialTheme.typography.titleMedium)
                        val totales = vm.totalesDelDia
                        Text("Subtotal ventas: ${totales.subtotal.comoMonto()}")
                        Text("Descuentos: -${totales.descuentos.comoMonto()}")
                        Text("Valor neto: ${totales.neto.comoMonto()}")
                        Text("IVA (${Pedido.TASA_IVA}%): ${totales.iva.comoMonto()}")
                        Text("Total vendido: ${totales.total.comoMonto()}", fontWeight = FontWeight.Bold)
                        Text("Completados: ${totales.completados} · Pendientes: ${totales.pendientes}")
                    }
                }
            }
        }

        item { TarjetaStock(vm) }

        item {
            val contexto = LocalContext.current
            // Intent implícito (ACTION_SEND): comparte la lista con la app que elija el usuario
            OutlinedButton(
                onClick = { IntentsExternos.iniciar(contexto, IntentsExternos.exportar(pedidos.toList())) },
                enabled = pedidos.isNotEmpty()
            ) { Text(stringResource(R.string.accion_exportar_pedidos)) }
        }
        item { OutlinedButton(onClick = vm::volver) { Text("Inicio") } }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFE1F2FF)
@Composable
private fun BienvenidaPreview() {
    PizzeriaIlNonoTheme { BienvenidaScreen() }
}
