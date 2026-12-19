package com.example.pizzeriailnono

import android.content.Context
import androidx.annotation.VisibleForTesting
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.setValue

// Pedidos del día compartidos por todos los componentes de la app: las dos actividades, el servicio
// de notificaciones, el Content Provider y el Broadcast Receiver. Viven en memoria, igual que antes.
object AlmacenPedidos {
    val pedidos = mutableStateListOf<Pedido>()

    // Sube cuando cambia algo que Compose no observa solo (el estado de un pedido)
    var version by mutableIntStateOf(0)
        private set

    fun estadoDe(pedido: Pedido): EstadoPedido = version.let { pedido.estado }

    // Las pruebas parten siempre de un día sin pedidos
    @VisibleForTesting
    fun reiniciar() {
        pedidos.clear()
        version = 0
    }

    fun pendientes(): Int = pedidos.count { !it.estado.esCompletado }

    // Avanza el estado del pedido y, al salir a reparto, avisa al cliente con el servicio
    fun avanzar(contexto: Context, pedido: Pedido) {
        if (pedido.estado.siguiente() == null) return
        pedido.avanzarEstado()
        version++
        RegistroActividad.registrar(TipoActividad.PEDIDO, "Pedido #${pedido.numero} (${pedido.cliente.nombre}) pasó a '${pedido.estado.texto}'.")
        if (pedido.estado == EstadoPedido.EN_CAMINO) NotificacionPedidoService.avisar(
            contexto,
            pedido.numero,
            "Tu pedido #${pedido.numero} va en camino",
            "${pedido.repartidor.nombre} lleva ${pedido.detallePizzas} a ${pedido.cliente.direccion}."
        )
    }
}
