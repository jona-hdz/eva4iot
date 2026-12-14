package com.example.estacionamiento.datos

import androidx.compose.runtime.*
import com.example.estacionamiento.modelos.Estacionamiento
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.delay

const val MINUTOS_RESERVA = 5

fun coleccionEstacionamientos() = FirebaseFirestore.getInstance().collection("estacionamientos")

fun miUid() = FirebaseAuth.getInstance().currentUser?.uid ?: ""

object Lugares {
    val lista = mutableStateListOf<Estacionamiento>()
    var error by mutableStateOf("")
    private var escucha: ListenerRegistration? = null
    private var yaCree = false

    fun escuchar() {
        if (escucha != null) return
        escucha = coleccionEstacionamientos().addSnapshotListener { datos, e ->
            if (e != null) {
                error = "No se pudieron cargar los estacionamientos. Revisa tu internet."
                return@addSnapshotListener
            }
            if (datos == null) return@addSnapshotListener
            error = ""

            // la primera vez no hay nada: creo los 6 lugares
            if (datos.isEmpty && !datos.metadata.isFromCache) {
                crearLugaresIniciales()
                return@addSnapshotListener
            }

            lista.clear()
            for (doc in datos.documents) {
                lista.add(
                    Estacionamiento(
                        id = doc.id,
                        codigo = doc.getString("codigo") ?: "",
                        zona = doc.getString("zona") ?: "",
                        ocupado = doc.getBoolean("ocupado") ?: false,
                        conSensor = doc.getBoolean("conSensor") ?: false,
                        reservadoPor = doc.getString("reservadoPor") ?: "",
                        reservadoHasta = doc.getLong("reservadoHasta") ?: 0,
                        usadoPor = doc.getString("usadoPor") ?: "",
                        ocupadoDesde = doc.getLong("ocupadoDesde") ?: 0
                    )
                )
            }
        }
    }

    fun dejarDeEscuchar() {
        escucha?.remove()
        escucha = null
        lista.clear()
    }

    private fun crearLugaresIniciales() {
        if (yaCree) return
        yaCree = true
        val lugares = listOf(
            "E1" to "Patio", "E2" to "Patio",
            "E3" to "Planta 1", "E4" to "Planta 1",
            "E5" to "Planta 2", "E6" to "Planta 2"
        )
        for ((codigo, zona) in lugares) {
            coleccionEstacionamientos().document(codigo).set(
                hashMapOf(
                    "codigo" to codigo, "zona" to zona,
                    "ocupado" to false, "conSensor" to (codigo == "E1"),
                    "reservadoPor" to "", "reservadoHasta" to 0L,
                    "usadoPor" to "", "ocupadoDesde" to 0L
                )
            )
        }
    }
}

private fun ordenZona(zona: String) = when {
    zona.contains("patio", ignoreCase = true) -> 0
    zona.contains("1") -> 1
    zona.contains("2") -> 2
    else -> 3
}

@Composable
fun rememberEstacionamientos(): List<Estacionamiento> {
    return Lugares.lista.sortedWith(compareBy({ ordenZona(it.zona) }, { it.codigo }))
}

@Composable
fun rememberAhora(): Long {
    var ahora by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            ahora = System.currentTimeMillis()
        }
    }
    return ahora
}

//si estoy conectado uso lo que dice el Arduino
fun estaOcupado(lugar: Estacionamiento): Boolean {
    return if (lugar.conSensor && Dispositivo.conectado) Dispositivo.lugarOcupado
    else lugar.ocupado
}

fun estaReservado(lugar: Estacionamiento, ahora: Long): Boolean {
    return !estaOcupado(lugar) && lugar.reservadoHasta > ahora
}

fun reservar(lugar: Estacionamiento) {
    if (!Dispositivo.conectado) return
    coleccionEstacionamientos().document(lugar.id).update(
        mapOf("reservadoPor" to miUid(), "reservadoHasta" to System.currentTimeMillis() + MINUTOS_RESERVA * 60_000L)
    )
    if (lugar.conSensor) Dispositivo.enviarComando("RESERVAR")
    ColaLocal.guardar("evento", "Reservaste el ${lugar.codigo} por $MINUTOS_RESERVA minutos")
}

fun cancelarReserva(lugar: Estacionamiento) {
    coleccionEstacionamientos().document(lugar.id).update(mapOf("reservadoPor" to "", "reservadoHasta" to 0L))
    if (lugar.conSensor) Dispositivo.enviarComando("CANCELAR_RESERVA")
    ColaLocal.guardar("evento", "Cancelaste la reserva del ${lugar.codigo}")
}

fun ocuparLugar(lugar: Estacionamiento) {
    coleccionEstacionamientos().document(lugar.id).update(
        mapOf(
            "ocupado" to true, "usadoPor" to miUid(), "ocupadoDesde" to System.currentTimeMillis(),
            "reservadoPor" to "", "reservadoHasta" to 0L  // ya llego, la reserva se cumplio
        )
    )
}

fun liberarLugar(lugar: Estacionamiento) {
    coleccionEstacionamientos().document(lugar.id).update(
        mapOf("ocupado" to false, "usadoPor" to "", "ocupadoDesde" to 0L)
    )
}


private fun conElLugarConSensor(accion: (DocumentSnapshot) -> Unit) {
    coleccionEstacionamientos().whereEqualTo("conSensor", true).get().addOnSuccessListener { datos ->
        for (doc in datos.documents) accion(doc)
    }
}

// Guardo en Firestore lo que dice el sensor
fun guardarEstadoSensor(ocupado: Boolean) {
    conElLugarConSensor { doc ->
        val antes = doc.getBoolean("ocupado") ?: false
        if (ocupado && !antes) {
            doc.reference.update(mapOf("ocupado" to true, "ocupadoDesde" to System.currentTimeMillis()))
        } else if (!ocupado && antes) {
            doc.reference.update(mapOf("ocupado" to false, "ocupadoDesde" to 0L, "usadoPor" to ""))
        }
    }
}

fun reservaVencidaEnSensor() {
    conElLugarConSensor { it.reference.update(mapOf("reservadoPor" to "", "reservadoHasta" to 0L)) }
}

// llego el auto que tenia la reserva
fun reservaCumplidaEnSensor() {
    conElLugarConSensor { doc ->
        val quien = doc.getString("reservadoPor") ?: ""
        if (quien.isNotEmpty()) {
            doc.reference.update(mapOf("usadoPor" to quien, "reservadoPor" to "", "reservadoHasta" to 0L))
        }
    }
}

fun tiempoTexto(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    val horas = s / 3600
    val minutos = (s % 3600) / 60
    val segundos = s % 60
    return if (horas > 0) "%d:%02d:%02d".format(horas, minutos, segundos)
    else "%02d:%02d".format(minutos, segundos)
}
