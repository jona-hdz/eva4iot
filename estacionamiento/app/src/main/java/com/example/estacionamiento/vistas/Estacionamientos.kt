package com.example.estacionamiento.vistas

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.example.estacionamiento.datos.*
import com.example.estacionamiento.modelos.Estacionamiento
import com.example.estacionamiento.ui.theme.fondoAviso
import com.example.estacionamiento.ui.theme.fondoOcupado
import com.example.estacionamiento.ui.theme.textoTarjeta

@Composable
fun Estacionamientos(navController: NavHostController) {
    val lugares = rememberEstacionamientos()
    val ahora = rememberAhora()
    var filtro by rememberSaveable { mutableStateOf("Todos") }

    val filtrados = when (filtro) {
        "Libres" -> lugares.filter { !estaOcupado(it) && !estaReservado(it, ahora) }
        "Reservados" -> lugares.filter { estaReservado(it, ahora) }
        "Ocupados" -> lugares.filter { estaOcupado(it) }
        else -> lugares
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text("Todos los Estacionamientos", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text(
            "Mostrando ${filtrados.size} de ${lugares.size}",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            for (opcion in listOf("Todos", "Libres", "Reservados", "Ocupados")) {
                FilterChip(selected = filtro == opcion, onClick = { filtro = opcion }, label = { Text(opcion) })
            }
        }
        Spacer(modifier = Modifier.height(12.dp))

        if (filtrados.isEmpty()) Text("No hay estacionamientos con este filtro")

        GrillaEstacionamientos(filtrados, ahora) { lugar ->
            BotonesLugar(lugar, ahora, lugares)
        }

        Spacer(modifier = Modifier.height(16.dp))
        OutlinedButton(onClick = { navController.popBackStack() }, modifier = Modifier.fillMaxWidth()) {
            Text("Regresar al Panel Principal")
        }
    }
}

@Composable
fun BotonesLugar(
    lugar: Estacionamiento,
    ahora: Long,
    lugares: List<Estacionamiento>,
    permitirOcupar: Boolean = true
) {
    val yo = miUid()
    val tengoReserva = lugares.any { it.reservadoPor == yo && estaReservado(it, ahora) }
    val estoyEstacionado = lugares.any { it.usadoPor == yo && estaOcupado(it) }
    val libre = !estaOcupado(lugar) && !estaReservado(lugar, ahora)
    val ancho = Modifier.fillMaxWidth()

    // los botones van uno debajo del otro y a lo ancho de la tarjeta
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        when {
            estaOcupado(lugar) && lugar.usadoPor == yo && !lugar.conSensor && permitirOcupar ->
                OutlinedButton(onClick = { liberarLugar(lugar) }, modifier = ancho) { Text("Liberar") }

            // es mi reserva
            estaReservado(lugar, ahora) && lugar.reservadoPor == yo -> {
                if (!lugar.conSensor && permitirOcupar) {
                    Button(onClick = { ocuparLugar(lugar) }, modifier = ancho) { Text("Llegué") }
                }
                OutlinedButton(onClick = { cancelarReserva(lugar) }, modifier = ancho) { Text("Cancelar") }
            }

            libre -> {
                Button(
                    onClick = { reservar(lugar) },
                    enabled = Dispositivo.conectado && !tengoReserva && !estoyEstacionado,
                    modifier = ancho
                ) { Text("Reservar") }
                if (permitirOcupar && !lugar.conSensor) {
                    OutlinedButton(
                        onClick = { ocuparLugar(lugar) },
                        enabled = !estoyEstacionado,
                        modifier = ancho
                    ) { Text("Ocupar") }
                }
            }
        }
    }
}

//pone 3 columnas en vez de 2 dependiendo del tamaño.
@Composable
fun GrillaEstacionamientos(
    lugares: List<Estacionamiento>,
    ahora: Long,
    botones: (@Composable (Estacionamiento) -> Unit)? = null
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val columnas = if (maxWidth > 600.dp) 3 else 2

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            for (fila in lugares.chunked(columnas)) {
                Row(
                    modifier = Modifier.height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    for (lugar in fila) {
                        TarjetaLugar(lugar, ahora, Modifier.weight(1f).fillMaxHeight(), botones)
                    }
                    repeat(columnas - fila.size) { Spacer(modifier = Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
fun TarjetaLugar(
    lugar: Estacionamiento,
    ahora: Long,
    modifier: Modifier = Modifier,
    botones: (@Composable (Estacionamiento) -> Unit)? = null
) {
    val ocupado = estaOcupado(lugar)
    val reservado = estaReservado(lugar, ahora)

    val fondo = when {
        ocupado -> fondoOcupado()
        reservado -> fondoAviso()
        else -> MaterialTheme.colorScheme.surfaceVariant
    }

    val estado = when {
        ocupado && lugar.usadoPor == miUid() && lugar.ocupadoDesde > 0 ->
            "Tu auto · " + tiempoTexto(ahora - lugar.ocupadoDesde)
        ocupado -> "Ocupado"
        reservado && lugar.reservadoPor == miUid() -> "Tu reserva · " + tiempoTexto(lugar.reservadoHasta - ahora)
        reservado -> "Reservado"
        else -> "Disponible"
    }

    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = fondo,
            contentColor = if (ocupado || reservado) textoTarjeta() else MaterialTheme.colorScheme.onSurfaceVariant
        )
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Estacionamiento ${lugar.codigo}", fontWeight = FontWeight.Bold, fontSize = 15.sp, textAlign = TextAlign.Center)
            Text(lugar.zona, fontSize = 12.sp)
            Spacer(modifier = Modifier.height(4.dp))
            Text(estado, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, textAlign = TextAlign.Center)
            botones?.invoke(lugar)
        }
    }
}
