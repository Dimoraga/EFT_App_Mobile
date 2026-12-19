package com.example.pizzeriailnono

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import android.content.BroadcastReceiver
import com.example.pizzeriailnono.ui.theme.PizzeriaIlNonoTheme

class MainActivity : ComponentActivity() {

    // El ViewModel conserva el pedido, el inventario y los pedidos del día al rotar la pantalla
    private val viewModel: PizzeriaViewModel by viewModels()

    private val authViewModel: AuthViewModel by viewModels()

    private var receptorWifi: BroadcastReceiver? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // En algunos emuladores el splash del sistema (Android 12+) se queda tapando la app.
        // Se retira en cuanto la app dibuja su primer frame.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            splashScreen.setOnExitAnimationListener { splashView -> splashView.remove() }
        }
        // Íconos claros sobre la barra superior azul y oscuros sobre el fondo claro inferior,
        // sin depender del modo claro u oscuro del teléfono
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        Notificaciones.crearCanales(this)
        receptorWifi = ConexionWifiReceiver.registrar(this)
        setContent {
            PizzeriaIlNonoTheme {
                PizzeriaApp(viewModel, authViewModel)
            }
        }
    }

    override fun onDestroy() {
        receptorWifi?.let(::unregisterReceiver)
        super.onDestroy()
    }
}
