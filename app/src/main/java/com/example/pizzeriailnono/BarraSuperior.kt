package com.example.pizzeriailnono

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight

private class OpcionMenu(@StringRes val texto: Int, @DrawableRes val icono: Int, val destino: Pantalla)

private val opcionesMenu = listOf(
    OpcionMenu(R.string.menu_clientes, R.drawable.ic_clientes, Pantalla.CLIENTES),
    OpcionMenu(R.string.menu_productos, R.drawable.ic_productos, Pantalla.PRODUCTOS),
    OpcionMenu(R.string.menu_pedidos, R.drawable.ic_pedidos, Pantalla.PEDIDOS),
    OpcionMenu(R.string.menu_actividad, R.drawable.ic_pedidos, Pantalla.ACTIVIDAD)
)

// Cada sección tiene su color para reconocerla de un vistazo (en el menú y en el progreso)
@Composable
fun colorDe(destino: Pantalla) = when (destino) {
    Pantalla.CLIENTES -> MaterialTheme.colorScheme.secondary
    Pantalla.PEDIDOS -> MaterialTheme.colorScheme.tertiary
    else -> MaterialTheme.colorScheme.primary
}

// Barra superior de la app: en la pantalla principal muestra el menú y en las demás, la flecha para volver
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BarraSuperior(
    sesionIniciada: Boolean,
    enInicio: Boolean,
    menuHabilitado: Boolean,
    onVolver: () -> Unit,
    onElegir: (Pantalla) -> Unit,
    onRepartidores: () -> Unit,
    onCerrarSesion: () -> Unit
) {
    TopAppBar(
        title = { Text(stringResource(R.string.app_name), fontWeight = FontWeight.Bold) },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.secondary,
            titleContentColor = MaterialTheme.colorScheme.onSecondary,
            navigationIconContentColor = MaterialTheme.colorScheme.onSecondary,
            actionIconContentColor = MaterialTheme.colorScheme.onSecondary
        ),
        navigationIcon = {
            AnimatedVisibility(visible = sesionIniciada && !enInicio, enter = entradaIcono, exit = salidaIcono) {
                IconButton(onClick = onVolver) {
                    Icon(painterResource(R.drawable.ic_volver), contentDescription = stringResource(R.string.volver_atras))
                }
            }
        },
        actions = {
            AnimatedVisibility(visible = sesionIniciada && enInicio, enter = entradaSuave, exit = salidaSuave) {
                MenuPrincipal(menuHabilitado, onElegir, onRepartidores, onCerrarSesion)
            }
        }
    )
}

@Composable
private fun MenuPrincipal(habilitado: Boolean, onElegir: (Pantalla) -> Unit, onRepartidores: () -> Unit, onCerrarSesion: () -> Unit) {
    var abierto by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { abierto = true }, enabled = habilitado) {
            Icon(painterResource(R.drawable.ic_menu), contentDescription = stringResource(R.string.abrir_menu))
        }
        DropdownMenu(expanded = abierto, onDismissRequest = { abierto = false }) {
            opcionesMenu.forEach { opcion ->
                DropdownMenuItem(
                    text = { Text(stringResource(opcion.texto)) },
                    // El texto ya describe la opción, por eso el ícono es decorativo
                    leadingIcon = {
                        Icon(painterResource(opcion.icono), contentDescription = null, tint = colorDe(opcion.destino))
                    },
                    onClick = { abierto = false; onElegir(opcion.destino) }
                )
            }
            // Esta opción abre otra actividad, no otra pantalla de esta
            DropdownMenuItem(
                text = { Text(stringResource(R.string.menu_repartidores)) },
                leadingIcon = {
                    Icon(painterResource(R.drawable.ic_clientes), contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                },
                onClick = { abierto = false; onRepartidores() }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.menu_cerrar_sesion)) },
                onClick = { abierto = false; onCerrarSesion() }
            )
        }
    }
}
