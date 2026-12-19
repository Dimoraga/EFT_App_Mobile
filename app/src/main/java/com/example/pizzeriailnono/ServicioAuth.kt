package com.example.pizzeriailnono

import android.content.Context
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

// Almacenamiento clave-valor de las credenciales (SharedPreferences en la app, un mapa en las pruebas)
interface AlmacenCredenciales {
    fun leer(clave: String): String?
    fun guardar(valores: Map<String, String?>)   // null elimina la clave; todo se guarda junto
}

class AlmacenPreferencias(contexto: Context) : AlmacenCredenciales {
    // Fuera del respaldo automático (ver backup_rules / data_extraction_rules): las credenciales no salen del equipo
    private val prefs = contexto.applicationContext.getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE)

    override fun leer(clave: String): String? = prefs.getString(clave, null)

    override fun guardar(valores: Map<String, String?>) {
        prefs.edit().apply { valores.forEach { (k, v) -> if (v == null) remove(k) else putString(k, v) } }.apply()
    }

    companion object {
        const val ARCHIVO = "credenciales"
    }
}

sealed interface ResultadoAuth {
    data object Exito : ResultadoAuth
    // Tras crear la cuenta o restablecer la clave, se entrega un código de recuperación nuevo (se muestra una sola vez)
    data class ExitoConCodigo(val codigoRecuperacion: String) : ResultadoAuth
    data class Error(val mensaje: String) : ResultadoAuth
}

// Autenticación local de la persona autorizada a usar la app.
// - Claves y código de recuperación se guardan solo como hash PBKDF2-HMAC-SHA256 con sal propia.
// - Tras MAX_INTENTOS fallidos se bloquea el acceso (inicio de sesión y restablecimiento) por BLOQUEO_MS.
class ServicioAuth(
    private val almacen: AlmacenCredenciales,
    private val ahora: () -> Long = System::currentTimeMillis,
    private val iteraciones: Int = ITERACIONES
) {
    companion object {
        const val MAX_INTENTOS = 5
        const val BLOQUEO_MS = 5 * 60_000L
        const val LARGO_MINIMO_CLAVE = 8
        const val LARGO_MINIMO_USUARIO = 3
        private const val ITERACIONES = 120_000
        private const val ALFABETO_CODIGO = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"   // sin 0/O/1/I para evitar confusiones
        private const val K_USUARIO = "usuario"
        private const val K_CLAVE = "clave_hash"
        private const val K_CODIGO = "codigo_hash"
        private const val K_FALLOS = "fallos"
        private const val K_BLOQUEO = "bloqueado_hasta"
        private val random = SecureRandom()
    }

    val hayCuenta: Boolean get() = almacen.leer(K_USUARIO) != null

    // ---------- Crear la cuenta (solo la primera vez) ----------
    fun crearCuenta(usuario: String, clave: String, repetirClave: String): ResultadoAuth {
        if (hayCuenta) return ResultadoAuth.Error("Ya existe una cuenta autorizada.")
        validarUsuario(usuario)?.let { return ResultadoAuth.Error(it) }
        validarClave(clave)?.let { return ResultadoAuth.Error(it) }
        if (clave != repetirClave) return ResultadoAuth.Error("Las contraseñas no coinciden.")
        val codigo = generarCodigo()
        almacen.guardar(
            mapOf(
                K_USUARIO to usuario.normalizado(),
                K_CLAVE to hashear(clave),
                K_CODIGO to hashear(normalizarCodigo(codigo)),
                K_FALLOS to null, K_BLOQUEO to null
            )
        )
        return ResultadoAuth.ExitoConCodigo(codigo)
    }

    // ---------- Inicio de sesión ----------
    fun iniciarSesion(usuario: String, clave: String): ResultadoAuth {
        bloqueo()?.let { return it }
        val esperado = almacen.leer(K_USUARIO)
        val hash = almacen.leer(K_CLAVE)
        // Mismo mensaje si falla el usuario o la clave: no revela cuál de los dos existe
        val ok = esperado != null && hash != null && usuario.normalizado() == esperado && verificar(clave, hash)
        return if (ok) { limpiarFallos(); ResultadoAuth.Exito } else registrarFallo("Usuario o contraseña incorrectos.")
    }

    // ---------- Restablecimiento de contraseña ----------
    // Se prueba con el código de recuperación entregado al crear la cuenta. Cada código sirve una sola vez:
    // al restablecer se emite uno nuevo.
    fun restablecerClave(usuario: String, codigo: String, nuevaClave: String, repetirClave: String): ResultadoAuth {
        bloqueo()?.let { return it }
        validarClave(nuevaClave)?.let { return ResultadoAuth.Error(it) }
        if (nuevaClave != repetirClave) return ResultadoAuth.Error("Las contraseñas no coinciden.")
        val esperado = almacen.leer(K_USUARIO)
        val hashCodigo = almacen.leer(K_CODIGO)
        val ok = esperado != null && hashCodigo != null &&
            usuario.normalizado() == esperado && verificar(normalizarCodigo(codigo), hashCodigo)
        if (!ok) return registrarFallo("Usuario o código de recuperación incorrectos.")

        val nuevo = generarCodigo()
        almacen.guardar(
            mapOf(
                K_CLAVE to hashear(nuevaClave),
                K_CODIGO to hashear(normalizarCodigo(nuevo)),
                K_FALLOS to null, K_BLOQUEO to null
            )
        )
        return ResultadoAuth.ExitoConCodigo(nuevo)
    }

    // ---------- Validaciones ----------
    fun validarUsuario(usuario: String): String? = when {
        usuario.trim().length < LARGO_MINIMO_USUARIO -> "El usuario debe tener al menos $LARGO_MINIMO_USUARIO caracteres."
        else -> null
    }

    fun validarClave(clave: String): String? = when {
        clave.length < LARGO_MINIMO_CLAVE -> "La contraseña debe tener al menos $LARGO_MINIMO_CLAVE caracteres."
        clave.none { it.isLetter() } || clave.none { it.isDigit() } -> "La contraseña debe combinar letras y números."
        else -> null
    }

    // ---------- Bloqueo por intentos fallidos ----------
    private fun bloqueo(): ResultadoAuth.Error? {
        val hasta = almacen.leer(K_BLOQUEO)?.toLongOrNull() ?: return null
        val restante = hasta - ahora()
        if (restante <= 0) return null
        val minutos = (restante + 59_999) / 60_000
        return ResultadoAuth.Error("Demasiados intentos fallidos. Intenta de nuevo en $minutos min.")
    }

    private fun registrarFallo(mensaje: String): ResultadoAuth.Error {
        val fallos = (almacen.leer(K_FALLOS)?.toIntOrNull() ?: 0) + 1
        if (fallos >= MAX_INTENTOS) {
            almacen.guardar(mapOf(K_FALLOS to null, K_BLOQUEO to (ahora() + BLOQUEO_MS).toString()))
            return ResultadoAuth.Error("Demasiados intentos fallidos. Acceso bloqueado por ${BLOQUEO_MS / 60_000} min.")
        }
        almacen.guardar(mapOf(K_FALLOS to fallos.toString()))
        return ResultadoAuth.Error("$mensaje Intentos restantes: ${MAX_INTENTOS - fallos}.")
    }

    private fun limpiarFallos() = almacen.guardar(mapOf(K_FALLOS to null, K_BLOQUEO to null))

    // ---------- Hash y códigos ----------
    // Formato guardado: iteraciones$sal$hash (Base64)
    private fun hashear(secreto: String): String {
        val sal = ByteArray(16).also(random::nextBytes)
        val b64 = Base64.getEncoder()
        return listOf(iteraciones.toString(), b64.encodeToString(sal), b64.encodeToString(derivar(secreto, sal, iteraciones)))
            .joinToString("$")
    }

    private fun verificar(secreto: String, guardado: String): Boolean {
        val partes = guardado.split('$')
        if (partes.size != 3) return false
        val iter = partes[0].toIntOrNull() ?: return false
        val b64 = Base64.getDecoder()
        return MessageDigest.isEqual(derivar(secreto, b64.decode(partes[1]), iter), b64.decode(partes[2]))
    }

    private fun derivar(secreto: String, sal: ByteArray, iter: Int): ByteArray {
        val spec = PBEKeySpec(secreto.toCharArray(), sal, iter, 256)
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    // XXXX-XXXX-XXXX-XXXX con 80 bits de aleatoriedad
    private fun generarCodigo(): String =
        (1..16).map { ALFABETO_CODIGO[random.nextInt(ALFABETO_CODIGO.length)] }.chunked(4).joinToString("-") { it.joinToString("") }

    private fun normalizarCodigo(codigo: String) = codigo.filter { it.isLetterOrDigit() }.uppercase()
}
