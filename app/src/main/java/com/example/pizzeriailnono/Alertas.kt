package com.example.pizzeriailnono

enum class Severidad { ADVERTENCIA, CRITICA }

// 'clave' identifica la condición: mientras siga cumpliéndose no se vuelve a avisar
data class Alerta(
    val clave: String,
    val titulo: String,
    val texto: String,
    val severidad: Severidad,
    val numeroPedido: Int? = null
)

// Condiciones predefinidas que generan alertas automáticas
object ReglasAlertas {
    // La app promete entregar en menos de 40 minutos
    const val MINUTOS_MAXIMO_PEDIDO = 40

    // Ingrediente agotado (crítica) o con menos del 20% de lo inicial (advertencia)
    fun stock(estado: List<StockIngrediente>, unidad: (String) -> String): List<Alerta> =
        estado.mapNotNull { s ->
            when {
                s.disponible == 0 -> Alerta(
                    "stock:${s.ingrediente}:agotado", "Sin stock: ${s.ingrediente}",
                    "Se agotó ${s.ingrediente}. Las pizzas que lo usan no se pueden vender hasta reabastecer.",
                    Severidad.CRITICA
                )
                s.bajo -> Alerta(
                    "stock:${s.ingrediente}:bajo", "Stock bajo: ${s.ingrediente}",
                    "Quedan ${s.disponible} ${unidad(s.ingrediente)} de ${s.ingrediente} (de ${s.inicial} iniciales).",
                    Severidad.ADVERTENCIA
                )
                else -> null
            }
        }

    // Pedido que sigue sin salir a reparto pasado el tiempo prometido
    fun pedidosAtrasados(pedidos: List<Pedido>, ahora: Long): List<Alerta> =
        pedidos.filter { !it.estado.esCompletado && ahora - it.creadoEn > MINUTOS_MAXIMO_PEDIDO * 60_000L }
            .map { p ->
                val minutos = (ahora - p.creadoEn) / 60_000
                Alerta(
                    "atraso:${p.numero}", "Pedido #${p.numero} atrasado",
                    "El pedido de ${p.cliente.nombre} lleva $minutos min y sigue '${p.estado.texto}'.",
                    Severidad.CRITICA, p.numero
                )
            }
}

// Recuerda qué alertas están activas para avisar una sola vez por condición.
// Si la condición desaparece (se reabastece, el pedido sale) y vuelve a ocurrir, avisa de nuevo.
class MotorAlertas {
    private var conocidas: Set<String> = emptySet()

    var activas: List<Alerta> = emptyList()
        private set

    // Recibe las alertas que se cumplen ahora y devuelve solo las nuevas
    fun evaluar(candidatas: List<Alerta>): List<Alerta> {
        val nuevas = candidatas.filter { it.clave !in conocidas }
        conocidas = candidatas.mapTo(HashSet()) { it.clave }
        activas = candidatas.sortedByDescending { it.severidad }
        return nuevas
    }
}
