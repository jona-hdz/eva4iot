package com.example.estacionamiento.vistas

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.example.estacionamiento.datos.Dispositivo

@Composable
fun ConectarDispositivo(navController: NavHostController) {
    val context = LocalContext.current
    val prefs = context.getSharedPreferences("config_esp32", Context.MODE_PRIVATE)

    // cargo lo que se guardo la ultima vez
    var ipAddress by remember { mutableStateOf(prefs.getString("ip", "") ?: "") }
    var puerto by remember { mutableStateOf(prefs.getInt("puerto", 8080).toString()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Conexión con el dispositivo",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Escribe la dirección del dispositivo del estacionamiento",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(24.dp))

        OutlinedTextField(
            value = ipAddress,
            onValueChange = { ipAddress = it.trim() },
            label = { Text("Dirección del dispositivo (ej: 192.168.1.50)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        Spacer(modifier = Modifier.height(16.dp))

        OutlinedTextField(
            value = puerto,
            onValueChange = { puerto = it.trim() },
            label = { Text("Puerto") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Estado: ${Dispositivo.estado}",
            fontWeight = FontWeight.Medium,
            color = if (Dispositivo.conectado) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
        )

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = {
                val numeroPuerto = puerto.toIntOrNull()

                // reviso que la IP y el puerto tengan sentido
                if (!esIpValida(ipAddress)) {
                    Toast.makeText(context, "La dirección no es válida", Toast.LENGTH_SHORT).show()
                    return@Button
                }
                if (numeroPuerto == null || numeroPuerto !in 1..65535) {
                    Toast.makeText(context, "El puerto no es válido", Toast.LENGTH_SHORT).show()
                    return@Button
                }

                prefs.edit()
                    .putString("ip", ipAddress)
                    .putInt("puerto", numeroPuerto)
                    .putBoolean("auto", true) // al abrir la app se vuelve a conectar sola
                    .apply()

                Dispositivo.conectar(ipAddress, numeroPuerto)
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Conectar")
        }

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedButton(
            onClick = {
                // guardo que se desconecto para que no se vuelve a conectar solo
                prefs.edit().putBoolean("auto", false).apply()
                Dispositivo.desconectar()
            },
            enabled = Dispositivo.estado != "Desconectado",
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Desconectar")
        }

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedButton(
            onClick = { navController.popBackStack() },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Regresar al Panel Principal")
        }
    }
}

private fun esIpValida(ip: String): Boolean {
    val partes = ip.split(".")
    return partes.size == 4 && partes.all { (it.toIntOrNull() ?: -1) in 0..255 }
}
