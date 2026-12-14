package com.example.estacionamiento.datos

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

// Notificaciones
object Avisos {
    private const val CANAL = "avisos_estacionamiento"

    // canal
    fun crearCanal(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val canal = NotificationChannel(CANAL, "Avisos del estacionamiento", NotificationManager.IMPORTANCE_HIGH)
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(canal)
        }
    }

    fun mostrar(context: Context, id: Int, titulo: String, texto: String) {
        // pedir permiso
        val sinPermiso = Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (sinPermiso) {
            Toast.makeText(context, "$titulo: $texto", Toast.LENGTH_LONG).show()
            return
        }

        val notificacion = NotificationCompat.Builder(context, CANAL)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(titulo)
            .setContentText(texto)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(id, notificacion)
        } catch (e: SecurityException) {
            Toast.makeText(context, "$titulo: $texto", Toast.LENGTH_LONG).show()
        }
    }
}

@Composable
fun VigilanteAvisos() {
    val context = LocalContext.current
    val lugares = rememberEstacionamientos()
    val ahora = rememberAhora()
    var reservasAvisadas by remember { mutableStateOf(setOf<String>()) }
    var misLugares by remember { mutableStateOf(setOf<String>()) }

    LaunchedEffect(ahora) {
        // 1) reserva por vencer
        for (lugar in lugares) {
            if (lugar.reservadoPor != miUid() || !estaReservado(lugar, ahora)) continue
            val clave = lugar.id + lugar.reservadoHasta
            val quedan = lugar.reservadoHasta - ahora
            if (quedan <= 60_000 && clave !in reservasAvisadas) {
                Avisos.mostrar(context, 1, "¡Te queda 1 minuto!", "Tu reserva del ${lugar.codigo} se cancela si no llegas")
                reservasAvisadas = reservasAvisadas + clave
            }
        }

        val ahoraMios = lugares.filter { it.usadoPor == miUid() && estaOcupado(it) }.map { it.id }.toSet()
        for (id in misLugares - ahoraMios) {
            val lugar = lugares.find { it.id == id } ?: continue
            if (!estaOcupado(lugar)) {
                Avisos.mostrar(context, 2, "Estacionamiento libre", "El ${lugar.codigo} que estabas usando quedó libre")
                ColaLocal.guardar("evento", "Dejaste libre el ${lugar.codigo}")
            }
        }
        misLugares = ahoraMios
    }
}
