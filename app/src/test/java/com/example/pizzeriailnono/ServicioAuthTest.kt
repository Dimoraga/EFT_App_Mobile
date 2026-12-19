package com.example.pizzeriailnono

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ServicioAuthTest {
    private class AlmacenMemoria : AlmacenCredenciales {
        val datos = mutableMapOf<String, String>()
        override fun leer(clave: String) = datos[clave]
        override fun guardar(valores: Map<String, String?>) =
            valores.forEach { (k, v) -> if (v == null) datos.remove(k) else datos[k] = v }
    }

    private var reloj = 0L
    private val almacen = AlmacenMemoria()
    private val auth = ServicioAuth(almacen, ahora = { reloj }, iteraciones = 1000)

    private fun crear(): String =
        (auth.crearCuenta("Admin", "clave1234", "clave1234") as ResultadoAuth.ExitoConCodigo).codigoRecuperacion

    @Test fun creaCuentaYIniciaSesion() {
        assertFalse(auth.hayCuenta)
        crear()
        assertTrue(auth.hayCuenta)
        assertEquals(ResultadoAuth.Exito, auth.iniciarSesion("  ADMIN ", "clave1234"))
        assertTrue(auth.iniciarSesion("admin", "otra12345") is ResultadoAuth.Error)
        assertTrue(auth.iniciarSesion("otro", "clave1234") is ResultadoAuth.Error)
    }

    @Test fun noGuardaClavesEnTextoPlano() {
        val codigo = crear()
        assertTrue(almacen.datos.values.none { "clave1234" in it || codigo in it })
    }

    @Test fun rechazaClavesDebilesYSegundaCuenta() {
        assertTrue(auth.crearCuenta("admin", "corta1", "corta1") is ResultadoAuth.Error)
        assertTrue(auth.crearCuenta("admin", "sololetras", "sololetras") is ResultadoAuth.Error)
        assertTrue(auth.crearCuenta("admin", "clave1234", "distinta1234") is ResultadoAuth.Error)
        crear()
        assertTrue(auth.crearCuenta("otro", "clave1234", "clave1234") is ResultadoAuth.Error)
    }

    @Test fun restablecerConCodigoCambiaClaveYRotaElCodigo() {
        val codigo = crear()
        val r = auth.restablecerClave("admin", codigo.lowercase().replace("-", " "), "nueva5678", "nueva5678")
        val nuevo = (r as ResultadoAuth.ExitoConCodigo).codigoRecuperacion
        assertTrue(auth.iniciarSesion("admin", "clave1234") is ResultadoAuth.Error)
        assertEquals(ResultadoAuth.Exito, auth.iniciarSesion("admin", "nueva5678"))
        // El código usado ya no sirve; el nuevo sí
        assertTrue(auth.restablecerClave("admin", codigo, "otra9999", "otra9999") is ResultadoAuth.Error)
        assertTrue(auth.restablecerClave("admin", nuevo, "otra9999", "otra9999") is ResultadoAuth.ExitoConCodigo)
    }

    @Test fun bloqueaTrasVariosIntentosYSeLiberaConElTiempo() {
        crear()
        repeat(ServicioAuth.MAX_INTENTOS) { auth.iniciarSesion("admin", "mala12345") }
        // Bloqueado: ni la clave correcta entra
        assertTrue(auth.iniciarSesion("admin", "clave1234") is ResultadoAuth.Error)
        reloj += ServicioAuth.BLOQUEO_MS + 1
        assertEquals(ResultadoAuth.Exito, auth.iniciarSesion("admin", "clave1234"))
    }
}
