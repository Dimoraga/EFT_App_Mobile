package com.example.pizzeriailnono

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp

// Pantalla de acceso: se muestra mientras no haya una sesión iniciada
@Composable
fun AuthScreen(auth: AuthViewModel, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(24.dp)
            .widthIn(max = 600.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        when (auth.paso) {
            PasoAuth.CREAR_CUENTA -> CrearCuenta(auth)
            PasoAuth.INICIAR_SESION -> IniciarSesion(auth)
            PasoAuth.RESTABLECER -> Restablecer(auth)
            PasoAuth.MOSTRAR_CODIGO -> MostrarCodigo(auth)
        }
    }
}

@Composable
private fun CrearCuenta(auth: AuthViewModel) {
    Titulo("Crear cuenta de acceso")
    Text("Primera vez en la app: define la cuenta autorizada para administrar la pizzería.")
    CampoUsuario(auth)
    CampoClave("Contraseña (mín. ${ServicioAuth.LARGO_MINIMO_CLAVE}, letras y números)", auth.clave, { auth.clave = it }, auth)
    CampoClave("Repite la contraseña", auth.repetirClave, { auth.repetirClave = it }, auth)
    Mensajes(auth)
    Button(onClick = auth::crearCuenta, enabled = !auth.trabajando, modifier = Modifier.fillMaxWidth()) {
        Text(if (auth.trabajando) "Creando…" else "Crear cuenta")
    }
}

@Composable
private fun IniciarSesion(auth: AuthViewModel) {
    Titulo("Iniciar sesión")
    CampoUsuario(auth)
    CampoClave("Contraseña", auth.clave, { auth.clave = it }, auth)
    Mensajes(auth)
    Button(onClick = auth::iniciarSesion, enabled = !auth.trabajando, modifier = Modifier.fillMaxWidth()) {
        Text(if (auth.trabajando) "Verificando…" else "Entrar")
    }
    TextButton(onClick = { auth.irA(PasoAuth.RESTABLECER) }) { Text("¿Olvidaste tu contraseña?") }
}

@Composable
private fun Restablecer(auth: AuthViewModel) {
    Titulo("Restablecer contraseña")
    Text("Ingresa tu usuario y el código de recuperación que se te entregó al crear la cuenta.")
    CampoUsuario(auth)
    OutlinedTextField(
        value = auth.codigo, onValueChange = { auth.codigo = it },
        label = { Text("Código de recuperación") }, singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    CampoClave("Nueva contraseña", auth.clave, { auth.clave = it }, auth)
    CampoClave("Repite la nueva contraseña", auth.repetirClave, { auth.repetirClave = it }, auth)
    Mensajes(auth)
    Button(onClick = auth::restablecerClave, enabled = !auth.trabajando, modifier = Modifier.fillMaxWidth()) {
        Text(if (auth.trabajando) "Verificando…" else "Cambiar contraseña")
    }
    TextButton(onClick = { auth.irA(PasoAuth.INICIAR_SESION) }) { Text("Volver a iniciar sesión") }
}

@Composable
private fun MostrarCodigo(auth: AuthViewModel) {
    Titulo("Guarda tu código de recuperación")
    Text("Es la única forma de restablecer tu contraseña si la olvidas. Anótalo y guárdalo en un lugar seguro: no se vuelve a mostrar.")
    Card(Modifier.fillMaxWidth()) {
        Text(
            auth.codigoRecuperacion.orEmpty(),
            fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(16.dp)
        )
    }
    Button(onClick = auth::continuarTrasCodigo, modifier = Modifier.fillMaxWidth()) { Text("Ya lo guardé") }
}

@Composable
private fun CampoUsuario(auth: AuthViewModel) {
    OutlinedTextField(
        value = auth.usuario, onValueChange = { auth.usuario = it },
        label = { Text("Usuario") }, singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun CampoClave(etiqueta: String, valor: String, alCambiar: (String) -> Unit, auth: AuthViewModel) {
    OutlinedTextField(
        value = valor, onValueChange = alCambiar,
        label = { Text(etiqueta) }, singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        enabled = !auth.trabajando,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun Mensajes(auth: AuthViewModel) {
    auth.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    auth.mensaje?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
}
