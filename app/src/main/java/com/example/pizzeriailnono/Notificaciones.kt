package com.example.pizzeriailnono

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import androidx.core.app.TaskStackBuilder
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

object Notificaciones {
    const val CANAL_PEDIDOS = "pedidos"
    const val CANAL_SERVICIO = "servicio"
    const val CANAL_SISTEMA = "sistema"
    const val CANAL_ALERTAS = "alertas"

    fun crearCanales(contexto: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val gestor = contexto.getSystemService(NotificationManager::class.java)
        gestor.createNotificationChannel(
            NotificationChannel(CANAL_PEDIDOS, "Estado de tu pedido", NotificationManager.IMPORTANCE_HIGH)
        )
        gestor.createNotificationChannel(
            NotificationChannel(CANAL_SERVICIO, "Envío de avisos", NotificationManager.IMPORTANCE_MIN)
        )
        gestor.createNotificationChannel(
            NotificationChannel(CANAL_ALERTAS, "Alertas de la pizzería", NotificationManager.IMPORTANCE_HIGH)
        )
        gestor.createNotificationChannel(
            NotificationChannel(CANAL_SISTEMA, "Sincronización", NotificationManager.IMPORTANCE_DEFAULT)
        )
    }

    // Desde Android 13 hay que pedir el permiso para mostrar notificaciones
    fun permisoConcedido(contexto: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(contexto, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    // Con numeroPedido, tocar el aviso abre el seguimiento de repartidores en ese pedido (con MainActivity
    // como pantalla anterior); sin él, abre la pantalla principal.
    fun mostrar(contexto: Context, id: Int, canal: String, titulo: String, texto: String, numeroPedido: Int? = null) {
        if (!permisoConcedido(contexto)) return
        crearCanales(contexto)
        val banderas = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val abrirApp = if (numeroPedido != null) {
            TaskStackBuilder.create(contexto)
                .addNextIntentWithParentStack(RepartidoresActivity.intent(contexto, numeroPedido))
                .getPendingIntent(numeroPedido, banderas)
        } else {
            PendingIntent.getActivity(contexto, 0, Intent(contexto, MainActivity::class.java), banderas)
        }
        val notificacion = NotificationCompat.Builder(contexto, canal)
            .setSmallIcon(R.drawable.ic_pedidos)
            .setContentTitle(titulo)
            .setContentText(texto)
            .setStyle(NotificationCompat.BigTextStyle().bigText(texto))
            .setContentIntent(abrirApp)
            .setAutoCancel(true)
            .build()
        contexto.getSystemService(NotificationManager::class.java).notify(id, notificacion)
    }
}
