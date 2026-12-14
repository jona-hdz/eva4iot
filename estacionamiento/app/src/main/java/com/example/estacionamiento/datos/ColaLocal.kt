package com.example.estacionamiento.datos

import android.content.Context
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.example.estacionamiento.modelos.Evento
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

// Si no hay internet queda guardado y se sube solo cuando vuelve la conexion.
object ColaLocal {

    private const val MAX_EVENTOS = 100

    private lateinit var prefs: SharedPreferences
    private lateinit var conectividad: ConnectivityManager

    var pendientes by mutableIntStateOf(0)
        private set

    var version by mutableIntStateOf(0)
        private set

    private val subiendo = mutableSetOf<String>()

    fun iniciar(context: Context) {
        if (::prefs.isInitialized) return
        prefs = context.getSharedPreferences("cola_eventos", Context.MODE_PRIVATE)
        conectividad = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        pendientes = leerLista().length()
        conectividad.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, capacidades: NetworkCapabilities) {
                if (capacidades.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) sincronizar()
            }
        })
    }

    @Synchronized
    fun guardar(tipo: String, descripcion: String) {
        val lista = leerLista()

        val evento = JSONObject()
        evento.put("id", UUID.randomUUID().toString())
        evento.put("correo", FirebaseAuth.getInstance().currentUser?.email ?: "")
        evento.put("tipo", tipo)
        evento.put("descripcion", descripcion)
        evento.put("fecha", SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault()).format(Date()))
        evento.put("timestamp", System.currentTimeMillis())
        lista.put(evento)

        while (lista.length() > MAX_EVENTOS) {
            lista.remove(0)
        }

        escribirLista(lista)
        sincronizar()
    }

    fun leerEventos(): List<Evento> {
        val lista = leerLista()
        val eventos = mutableListOf<Evento>()
        for (i in 0 until lista.length()) {
            val e = lista.getJSONObject(i)
            if (e.optBoolean("oculto")) continue // el usuario lo "borro", pero igual se va a subir
            eventos.add(
                Evento(
                    id = e.getString("id"),
                    tipo = e.getString("tipo"),
                    descripcion = e.getString("descripcion"),
                    fecha = e.getString("fecha"),
                    pendiente = true
                )
            )
        }
        return eventos
    }

    @Synchronized
    fun ocultar(id: String) {
        val lista = leerLista()
        for (i in 0 until lista.length()) {
            val e = lista.getJSONObject(i)
            if (e.getString("id") == id) e.put("oculto", true)
        }
        escribirLista(lista)
    }

    @Synchronized
    fun quitar(id: String) {
        val lista = leerLista()
        val nueva = JSONArray()
        for (i in 0 until lista.length()) {
            val e = lista.getJSONObject(i)
            if (e.getString("id") != id) nueva.put(e)
        }
        escribirLista(nueva)
    }

    fun hayInternet(): Boolean {
        val red = conectividad.activeNetwork ?: return false
        val capacidades = conectividad.getNetworkCapabilities(red) ?: return false
        return capacidades.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                capacidades.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    fun sincronizar() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        if (!hayInternet()) return

        val db = FirebaseFirestore.getInstance()
        val historial = db.collection("usuarios").document(uid).collection("historial")
        val lista = leerLista()

        for (i in 0 until lista.length()) {
            val e = lista.getJSONObject(i)
            val id = e.getString("id")
            val esNuevo = synchronized(subiendo) { subiendo.add(id) }
            if (!esNuevo) continue
            val datos = hashMapOf(
                "tipo" to e.getString("tipo"),
                "descripcion" to e.getString("descripcion"),
                "fecha" to e.getString("fecha"),
                "timestamp" to e.getLong("timestamp"),
                "oculto" to e.optBoolean("oculto")
            )

            // uso un batch para que se guarde
            val batch = db.batch()
            batch.set(historial.document(id), datos)

            if (e.getString("tipo") == "barrera") {
                batch.set(
                    db.collection("registro_barreras").document(id),
                    datos + mapOf("uid" to uid, "correo" to e.optString("correo"))
                )
            }
            batch.commit()
                .addOnSuccessListener { quitar(id) }
                .addOnCompleteListener { synchronized(subiendo) { subiendo.remove(id) } }
        }
    }

    @Synchronized
    private fun leerLista(): JSONArray {
        return JSONArray(prefs.getString("lista", "[]"))
    }

    @Synchronized
    private fun escribirLista(lista: JSONArray) {
        prefs.edit().putString("lista", lista.toString()).apply()
        pendientes = lista.length()
        version++
    }
}
