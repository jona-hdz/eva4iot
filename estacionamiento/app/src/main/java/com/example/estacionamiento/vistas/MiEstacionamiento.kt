package com.example.estacionamiento.vistas

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.example.estacionamiento.datos.*
import com.example.estacionamiento.ui.theme.fondoAviso
import com.example.estacionamiento.ui.theme.fondoLibre
import com.example.estacionamiento.ui.theme.textoTarjeta

@Composable
fun MiEstacionamiento(navController: NavHostController) {
    val lugares = rememberEstacionamientos()
    val ahora = rememberAhora()

    val miLugar = lugares.find { it.usadoPor == miUid() && estaOcupado(it) }
    val miReserva = lugares.find { it.reservadoPor == miUid() && estaReservado(it, ahora) }

    Column(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Mi Estacionamiento", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(24.dp))

        when {
            miLugar != null -> {
                TarjetaGrande(
                    fondo = fondoLibre(),
                    titulo = "Estás en el ${miLugar.codigo}",
                    subtitulo = miLugar.zona,
                    grande = if (miLugar.ocupadoDesde > 0) tiempoTexto(ahora - miLugar.ocupadoDesde) else "--:--",
                    detalle = "Tiempo estacionado"
                )
                Spacer(modifier = Modifier.height(16.dp))
                if (miLugar.conSensor) {
                    Text(
                        "Este lugar se libera solo cuando sacas el auto.",
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                } else {
                    Button(onClick = { liberarLugar(miLugar) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Ya salí, liberar el lugar")
                    }
                }
            }

            miReserva != null -> {
                val quedan = miReserva.reservadoHasta - ahora
                TarjetaGrande(
                    fondo = fondoAviso(),
                    titulo = "Reservaste el ${miReserva.codigo}",
                    subtitulo = miReserva.zona,
                    grande = tiempoTexto(quedan),
                    detalle = "para llegar antes de que se cancele"
                )
                LinearProgressIndicator(
                    progress = { quedan / (MINUTOS_RESERVA * 60_000f) },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
                )
                if (miReserva.conSensor) {
                    Text("Cuando llegues, el lugar detectará tu auto solo.", fontSize = 13.sp, textAlign = TextAlign.Center)
                } else {
                    Button(onClick = { ocuparLugar(miReserva) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Ya llegué")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(onClick = { cancelarReserva(miReserva) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Cancelar reserva")
                }
            }

            else -> {
                Text("No estás usando ningún estacionamiento", textAlign = TextAlign.Center)
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = { navController.navigate("estacionamientos") { popUpTo("panel") } },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Ir a reservar uno")
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))
        OutlinedButton(onClick = { navController.popBackStack() }, modifier = Modifier.fillMaxWidth()) {
            Text("Regresar al Panel Principal")
        }
    }
}

@Composable
private fun TarjetaGrande(fondo: androidx.compose.ui.graphics.Color, titulo: String, subtitulo: String, grande: String, detalle: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = fondo, contentColor = textoTarjeta())
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(titulo, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(subtitulo, fontSize = 13.sp)
            Spacer(modifier = Modifier.height(12.dp))
            Text(grande, fontSize = 40.sp, fontWeight = FontWeight.Bold)
            Text(detalle, fontSize = 12.sp)
        }
    }
}
