package com.example.pizzeriailnono

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class PasoAuth { CREAR_CUENTA, INICIAR_SESION, RESTABLECER, MOSTRAR_CODIGO }

// Estado del acceso a la app. La sesión vive en memoria: al cerrar el proceso se vuelve a pedir la contraseña.
class AuthViewModel(app: Application) : AndroidViewModel(app) {

    private val servicio = ServicioAuth(AlmacenPreferencias(app))

    var sesionIniciada by mutableStateOf(false)
        private set
    var paso by mutableStateOf(if (servicio.hayCuenta) PasoAuth.INICIAR_SESION else PasoAuth.CREAR_CUENTA)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var mensaje by mutableStateOf<String?>(null)
        private set
    var trabajando by mutableStateOf(false)
        private set
    var codigoRecuperacion by mutableStateOf<String?>(null)
        private set

    var usuario by mutableStateOf("")
    var clave by mutableStateOf("")
    var repetirClave by mutableStateOf("")
    var codigo by mutableStateOf("")

    // Se abre sesión al terminar de ver el código solo si venimos de crear la cuenta
    private var abrirSesionAlContinuar = false

    fun irA(nuevo: PasoAuth) {
        paso = nuevo
        error = null
        mensaje = null
        clave = ""; repetirClave = ""; codigo = ""
    }

    // PBKDF2 es lento a propósito: se ejecuta fuera del hilo principal
    private fun ejecutar(bloque: () -> ResultadoAuth, alTerminar: (ResultadoAuth) -> Unit) {
        if (trabajando) return
        trabajando = true
        error = null
        viewModelScope.launch {
            val resultado = withContext(Dispatchers.Default) { bloque() }
            trabajando = false
            alTerminar(resultado)
        }
    }

    fun crearCuenta() {
        val u = usuario; val c = clave; val r = repetirClave
        ejecutar({ servicio.crearCuenta(u, c, r) }) { resultado ->
            when (resultado) {
                is ResultadoAuth.ExitoConCodigo -> {
                    RegistroActividad.registrar(TipoActividad.SESION, "Cuenta de acceso creada.", u.trim())
                    mostrarCodigo(resultado.codigoRecuperacion, abrirSesion = true)
                }
                is ResultadoAuth.Error -> error = resultado.mensaje
                ResultadoAuth.Exito -> Unit
            }
        }
    }

    fun iniciarSesion() {
        val u = usuario; val c = clave
        ejecutar({ servicio.iniciarSesion(u, c) }) { resultado ->
            when (resultado) {
                ResultadoAuth.Exito -> {
                    abrirSesion(u)
                    clave = ""
                }
                is ResultadoAuth.Error -> {
                    error = resultado.mensaje
                    RegistroActividad.registrar(TipoActividad.SESION, "Intento de inicio de sesión fallido.", u.trim().ifEmpty { "desconocido" })
                }
                is ResultadoAuth.ExitoConCodigo -> Unit
            }
        }
    }

    fun restablecerClave() {
        val u = usuario; val cod = codigo; val c = clave; val r = repetirClave
        ejecutar({ servicio.restablecerClave(u, cod, c, r) }) { resultado ->
            when (resultado) {
                is ResultadoAuth.ExitoConCodigo -> {
                    RegistroActividad.registrar(TipoActividad.SESION, "Contraseña restablecida con el código de recuperación.", u.trim())
                    mostrarCodigo(resultado.codigoRecuperacion, abrirSesion = false)
                }
                is ResultadoAuth.Error -> {
                    error = resultado.mensaje
                    RegistroActividad.registrar(TipoActividad.SESION, "Intento fallido de restablecer la contraseña.", u.trim().ifEmpty { "desconocido" })
                }
                ResultadoAuth.Exito -> Unit
            }
        }
    }

    private fun mostrarCodigo(nuevo: String, abrirSesion: Boolean) {
        codigoRecuperacion = nuevo
        abrirSesionAlContinuar = abrirSesion
        paso = PasoAuth.MOSTRAR_CODIGO
        clave = ""; repetirClave = ""; codigo = ""
    }

    // El usuario confirma que guardó el código
    fun continuarTrasCodigo() {
        codigoRecuperacion = null
        if (abrirSesionAlContinuar) {
            abrirSesion(usuario)
        } else {
            irA(PasoAuth.INICIAR_SESION)
            mensaje = "Contraseña actualizada. Ya puedes iniciar sesión."
        }
    }

    private fun abrirSesion(nombre: String) {
        RegistroActividad.usuario = nombre.trim()
        RegistroActividad.registrar(TipoActividad.SESION, "Inicio de sesión.")
        sesionIniciada = true
    }

    fun cerrarSesion() {
        RegistroActividad.registrar(TipoActividad.SESION, "Cierre de sesión.")
        RegistroActividad.usuario = RegistroActividad.SIN_SESION
        sesionIniciada = false
        usuario = ""
        irA(PasoAuth.INICIAR_SESION)
    }
}
