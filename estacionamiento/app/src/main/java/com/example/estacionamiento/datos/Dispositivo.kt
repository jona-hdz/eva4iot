package com.example.estacionamiento.datos

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.InetSocketAddress
import java.net.Socket

// Toda la comunicacion con el ESP32
object Dispositivo {

    private const val CLAVE_APP = "EST2026"
    const val SEGUNDOS_BARRERA = 25

    // lo que muestran las pantallas
    var estado by mutableStateOf("Desconectado")
    var conectado by mutableStateOf(false)
    var unoResponde by mutableStateOf(true)
    var lugarOcupado by mutableStateOf(false)
    var entradaAbierta by mutableStateOf(false)
    var salidaAbierta by mutableStateOf(false)

    var entradaAbiertaDesde by mutableLongStateOf(0L)
    var salidaAbiertaDesde by mutableLongStateOf(0L)

    private var ip = ""
    private var puerto = 8080
    private var quiereConexion = false
    private var socket: Socket? = null
    private var salida: PrintWriter? = null
    private var trabajo: Job? = null

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    fun conectar(nuevaIp: String, nuevoPuerto: Int) {
        ip = nuevaIp
        puerto = nuevoPuerto
        quiereConexion = true
        trabajo?.cancel()
        cerrarSocket()
        trabajo = scope.launch { bucleConexion() }
    }

    fun conectarConDatosGuardados(context: Context) {
        if (quiereConexion) return
        val prefs = context.getSharedPreferences("config_esp32", Context.MODE_PRIVATE)
        val ipGuardada = prefs.getString("ip", "") ?: ""
        val auto = prefs.getBoolean("auto", true) // false si apreto "Desconectar"
        if (ipGuardada.isNotBlank() && auto) conectar(ipGuardada, prefs.getInt("puerto", 8080))
    }

    // app en segundo plano se corta para ahorrar bateria
    fun pausar() {
        if (!quiereConexion) return
        conectado = false
        trabajo?.cancel()
        cerrarSocket()
        estado = "En pausa"
    }

    fun reanudar() {
        if (quiereConexion && trabajo?.isActive != true) {
            trabajo = scope.launch { bucleConexion() }
        }
    }

    fun desconectar() {
        quiereConexion = false
        conectado = false
        trabajo?.cancel()
        cerrarSocket()
        estado = "Desconectado"
    }

    fun enviarComando(comando: String) {
        if (conectado) scope.launch { enviar(comando) }
    }

    private fun enviar(contenido: String) {
        salida?.println(Cifrado.cifrar(Protocolo.armar(contenido)))
    }

    private fun cerrarSocket() {
        try { socket?.close() } catch (e: Exception) { }
        socket = null
        salida = null
    }

    // Reconexion automatica
    private suspend fun bucleConexion() = coroutineScope {
        while (isActive) {
            val s = Socket()
            var latido: Job? = null
            try {
                estado = "Conectando..."
                s.connect(InetSocketAddress(ip, puerto), 4000)
                s.soTimeout = 25000 // si en 25 s no llega nada, la conexion murio
                socket = s
                salida = PrintWriter(s.getOutputStream(), true)
                val entrada = BufferedReader(InputStreamReader(s.getInputStream()))

                enviar("AUTH,$CLAVE_APP") // primero la clave o el ESP32 me saca

                // un PING cada 10s
                latido = launch {
                    while (isActive) {
                        delay(10_000)
                        enviar("PING")
                    }
                }

                while (isActive) {
                    val linea = entrada.readLine() ?: break
                    procesar(linea)
                }
            } catch (e: Exception) {
            } finally {
                latido?.cancel()
                try { s.close() } catch (e: Exception) { }
                if (socket === s) {
                    socket = null
                    salida = null
                }
            }

            if (!isActive) break
            if (conectado) {
                conectado = false
                ColaLocal.guardar("alerta", "Se perdió la conexión con el estacionamiento")
            }
            estado = "Sin conexión, reintentando..."
            delay(5000)
        }
    }

    // lo que me manda el ESP32
    private fun procesar(linea: String) {
        val descifrado = Cifrado.descifrar(linea)
        val contenido = if (descifrado == null) null else Protocolo.leer(descifrado)
        if (contenido == null) {
            ColaLocal.guardar("alerta", "Llegó un mensaje con errores y no se usó")
            return
        }
        val partes = contenido.split(",")

        when (partes[0]) {
            "AUTH_OK" -> {
                conectado = true
                unoResponde = true
                estado = "Conectado"
                enviar("ESTADO")
            }
            "AUTH_ERROR" -> estado = "El dispositivo rechazó la conexión"
            "EST" -> {
                if (partes.size < 4) return
                lugarOcupado = partes[1] == "OCUPADO"
                guardarEstadoSensor(lugarOcupado)
                val entrada = partes[2] == "ABIERTA"
                val sale = partes[3] == "ABIERTA"
                if (entrada && !entradaAbierta) entradaAbiertaDesde = System.currentTimeMillis()
                if (sale && !salidaAbierta) salidaAbiertaDesde = System.currentTimeMillis()
                entradaAbierta = entrada
                salidaAbierta = sale
            }
            "CERRADA" -> ColaLocal.guardar("evento", "Barrera de ${partes.getOrElse(1) { "" }.lowercase()} cerrada")
            "ERR" -> ColaLocal.guardar("alerta", "No se pudo completar la acción, intenta otra vez")
            "UNO_OFF" -> {
                unoResponde = false
                ColaLocal.guardar("alerta", "Las barreras no responden, quedaron cerradas por seguridad")
            }
            "UNO_ON" -> {
                unoResponde = true
                ColaLocal.guardar("evento", "Las barreras volvieron a funcionar")
            }
            "RESERVA" -> when (partes.getOrElse(1) { "" }) {
                "CUMPLIDA" -> {
                    ColaLocal.guardar("evento", "Llegó el auto al lugar reservado (E1)")
                    reservaCumplidaEnSensor()
                }
                "VENCIDA" -> {
                    ColaLocal.guardar("alerta", "Pasaron $MINUTOS_RESERVA minutos y no llegó nadie, la reserva del E1 se canceló")
                    reservaVencidaEnSensor()
                }
            }
            "LOG" -> ColaLocal.guardar(
                "evento",
                when {
                    "OCUPADO" in partes -> "Mientras no estabas conectado, el E1 se ocupó"
                    "LIBRE" in partes -> "Mientras no estabas conectado, el E1 quedó libre"
                    else -> "Hubo actividad mientras no estabas conectado"
                }
            )
        }
    }
}
