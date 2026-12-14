package com.example.estacionamiento.vistas

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.example.estacionamiento.datos.*
import com.example.estacionamiento.ui.theme.Tema
import com.example.estacionamiento.ui.theme.fondoLibre
import com.example.estacionamiento.ui.theme.fondoOcupado
import com.example.estacionamiento.ui.theme.textoTarjeta
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun Panel(navController: NavHostController, auth: FirebaseAuth) {
    val context = LocalContext.current
    val lugares = rememberEstacionamientos()
    val ahora = rememberAhora()
    val libres = lugares.count { !estaOcupado(it) && !estaReservado(it, ahora) }
    val tengoReserva = lugares.any { it.reservadoPor == miUid() && estaReservado(it, ahora) }

    LaunchedEffect(Unit) {
        Dispositivo.conectarConDatosGuardados(context)
        ColaLocal.sincronizar()
    }

    val conectado = Dispositivo.conectado
    val puedeMandar = conectado && Dispositivo.unoResponde

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {

        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Panel Estacionamiento",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            // boton de modo oscuro / claro
            OutlinedButton(
                onClick = { Tema.cambiar(context) },
                contentPadding = PaddingValues(horizontal = 10.dp)
            ) {
                Text(if (Tema.oscuro) "☀" else "🌙")
            }
            Spacer(modifier = Modifier.width(6.dp))
            Button(onClick = {
                Dispositivo.desconectar()
                auth.signOut()
                navController.navigate("login") { popUpTo(navController.graph.id) { inclusive = true } }
            }) {
                Text("Salir")
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedButton(onClick = { navController.navigate("conectar") }, modifier = Modifier.fillMaxWidth()) {
            Text("Conexión con el dispositivo")
        }

        // aviso solo cuando hay un problema con la conexion
        val aviso = when {
            puedeMandar -> ""
            conectado -> "Las barreras no responden"
            Dispositivo.estado == "Conectando..." -> "Conectando con el dispositivo..."
            else -> "Dispositivo desconectado"
        }
        if (aviso.isNotEmpty()) {
            Text(
                aviso,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                textAlign = TextAlign.Center
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // control de barreras
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text("Control de Barreras", fontWeight = FontWeight.Bold, fontSize = 16.sp)

                Spacer(modifier = Modifier.height(8.dp))

                FilaBarrera(
                    nombre = "Entrada",
                    abierta = Dispositivo.entradaAbierta,
                    abiertaDesde = Dispositivo.entradaAbiertaDesde,
                    puedeAbrir = puedeMandar && (libres > 0 || tengoReserva),
                    puedeCerrar = puedeMandar,
                    onAbrir = {
                        Dispositivo.enviarComando("ENTRADA")
                        ColaLocal.guardar("barrera", "Abrió la barrera de ENTRADA")
                    },
                    onCerrar = { Dispositivo.enviarComando("CERRAR_ENTRADA") }
                )
                FilaBarrera(
                    nombre = "Salida",
                    abierta = Dispositivo.salidaAbierta,
                    abiertaDesde = Dispositivo.salidaAbiertaDesde,
                    puedeAbrir = puedeMandar,
                    puedeCerrar = puedeMandar,
                    onAbrir = {
                        Dispositivo.enviarComando("SALIDA")
                        ColaLocal.guardar("barrera", "Abrió la barrera de SALIDA")
                    },
                    onCerrar = { Dispositivo.enviarComando("CERRAR_SALIDA") }
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // ---------- menu ----------
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { navController.navigate("alertas") }, modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(0.dp)) { Text("Alertas") }
            OutlinedButton(onClick = { navController.navigate("historial") }, modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(0.dp)) { Text("Historial") }
            OutlinedButton(onClick = { navController.navigate("perfil") }, modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(0.dp)) { Text("Perfil") }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { navController.navigate("mi_estacionamiento") }, modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(0.dp)) { Text("Mi estacionamiento") }
            OutlinedButton(onClick = { navController.navigate("estacionamientos") }, modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(0.dp)) { Text("Ver todos") }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = if (libres > 0) fondoLibre() else fondoOcupado(),
                contentColor = textoTarjeta()
            )
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = if (Lugares.error.isNotEmpty()) Lugares.error
                    else if (lugares.isEmpty()) "Estado: cargando estacionamientos..."
                    else if (libres > 0) "Estado: $libres de ${lugares.size} lugares libres"
                    else "Estado: Estacionamiento LLENO",
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (ColaLocal.pendientes > 0) "${ColaLocal.pendientes} cambio(s) se guardarán cuando haya internet"
                    else "Todo guardado",
                    fontSize = 12.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))



        Text("Estacionamientos disponibles", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        for ((zona, deLaZona) in lugares.groupBy { it.zona }) {
            Text(zona, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 10.dp, bottom = 6.dp))

            val libresZona = deLaZona.filter { !estaOcupado(it) && !estaReservado(it, ahora) }
            if (libresZona.isEmpty()) {
                Text(
                    "Sin estacionamientos disponibles",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                GrillaEstacionamientos(libresZona, ahora) { lugar ->
                    BotonesLugar(lugar, ahora, lugares, permitirOcupar = false)
                }
            }
        }
    }
}

@Composable
private fun FilaBarrera(
    nombre: String,
    abierta: Boolean,
    abiertaDesde: Long,
    puedeAbrir: Boolean,
    puedeCerrar: Boolean,
    onAbrir: () -> Unit,
    onCerrar: () -> Unit
) {
    val total = Dispositivo.SEGUNDOS_BARRERA
    var quedan by remember { mutableIntStateOf(total) }

    LaunchedEffect(abierta, abiertaDesde) {
        while (abierta) {
            val pasaron = ((System.currentTimeMillis() - abiertaDesde) / 1000).toInt()
            quedan = (total - pasaron).coerceAtLeast(0)
            delay(1000)
        }
    }

    // Despues de apretar Abrir o Cerrar hay que esperar 5 segundos para apretar el otro.
    var espera by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    fun esperar5Segundos() {
        scope.launch {
            for (s in 5 downTo 1) {
                espera = s
                delay(1000)
            }
            espera = 0
        }
    }

    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            "$nombre: " + if (abierta) "Abierta" else "Cerrada",
            modifier = Modifier.weight(1f),
            fontWeight = if (abierta) FontWeight.Bold else FontWeight.Normal
        )
        // ancho fijo para que no se muevan cuando aparece el numero de la espera
        Button(
            onClick = { onAbrir(); esperar5Segundos() },
            enabled = puedeAbrir && !abierta && espera == 0,
            modifier = Modifier.width(92.dp),
            contentPadding = PaddingValues(0.dp)
        ) { Text(if (espera > 0 && !abierta) "Abrir ($espera)" else "Abrir") }
        Spacer(modifier = Modifier.width(6.dp))
        OutlinedButton(
            onClick = { onCerrar(); esperar5Segundos() },
            enabled = puedeCerrar && abierta && espera == 0,
            modifier = Modifier.width(92.dp),
            contentPadding = PaddingValues(0.dp)
        ) { Text(if (espera > 0 && abierta) "Cerrar ($espera)" else "Cerrar") }
    }

    // Este espacio siempre ocupa lo mismo. Si la barrera esta cerrada queda vacio
    Box(modifier = Modifier.fillMaxWidth().height(28.dp), contentAlignment = Alignment.CenterStart) {
        if (abierta) {
            Column {
                Text("Se cierra sola en $quedan s", fontSize = 11.sp)
                LinearProgressIndicator(
                    progress = { quedan / total.toFloat() },
                    modifier = Modifier.fillMaxWidth().height(4.dp)
                )
            }
        }
    }
}
