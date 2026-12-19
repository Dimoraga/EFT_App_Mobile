package com.example.pizzeriailnono

import androidx.compose.runtime.mutableStateListOf

enum class TipoActividad(val texto: String) {
    SESION("Sesión"),
    CLIENTE("Cliente"),
    PRODUCTO("Producto"),
    PEDIDO("Pedido"),
    STOCK("Stock"),
    ALERTA("Alerta"),
    CONSULTA("Consulta")
}

class Actividad(
    val id: Int,
    val momento: Long,
    val tipo: TipoActividad,
    val usuario: String,
    val descripcion: String
)

// Bitácora de interacciones y transacciones. Vive en memoria, como el resto de los datos de la app,
// y conserva solo las últimas MAXIMO entradas.
object RegistroActividad {
    const val MAXIMO = 500
    const val SIN_SESION = "sin sesión"

    // De la más antigua a la más reciente
    val entradas = mutableStateListOf<Actividad>()

    // Quién realiza las acciones: lo fija el inicio y cierre de sesión
    var usuario: String = SIN_SESION

    private var siguienteId = 1

    fun registrar(
        tipo: TipoActividad,
        descripcion: String,
        autor: String = usuario,
        momento: Long = System.currentTimeMillis()
    ) {
        entradas.add(Actividad(siguienteId++, momento, tipo, autor, descripcion))
        if (entradas.size > MAXIMO) entradas.removeRange(0, entradas.size - MAXIMO)
    }

    fun reiniciar() {
        entradas.clear()
        siguienteId = 1
        usuario = SIN_SESION
    }
}
