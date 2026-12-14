package com.example.estacionamiento.vistas

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.example.estacionamiento.datos.ColaLocal
import com.example.estacionamiento.modelos.Evento
import com.example.estacionamiento.ui.theme.fondoOcupado
import com.example.estacionamiento.ui.theme.textoRojo
import com.example.estacionamiento.ui.theme.textoTarjeta
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query

// Los eventos se crean solos con ColaLocal.guardar, aqui se leen y se pueden borrar.
@Composable
fun Historial(navController: NavHostController, soloAlertas: Boolean = false) {
    val uid = FirebaseAuth.getInstance().currentUser?.uid ?: ""
    val historial = FirebaseFirestore.getInstance()
        .collection("usuarios").document(uid).collection("historial")
    val eventosNube = remember { mutableStateListOf<Evento>() }

    DisposableEffect(uid) {
        val escucha = historial.orderBy("timestamp", Query.Direction.DESCENDING).limit(100)
            .addSnapshotListener { datos, _ ->
                if (datos == null) return@addSnapshotListener
                eventosNube.clear()
                for (doc in datos.documents) {
                    // los que el usuario "borro" siguen en la base de datos, solo no los muestro
                    if (doc.getBoolean("oculto") == true) continue
                    eventosNube.add(
                        Evento(
                            id = doc.id,
                            tipo = doc.getString("tipo") ?: "evento",
                            descripcion = doc.getString("descripcion") ?: "",
                            fecha = doc.getString("fecha") ?: ""
                        )
                    )
                }
            }
        onDispose { escucha.remove() }
    }

    val locales = remember(ColaLocal.version) { ColaLocal.leerEventos().reversed() }
    val lista = (locales + eventosNube.filter { e -> locales.none { it.id == e.id } })
        .filter { !soloAlertas || it.tipo == "alerta" }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text(
            if (soloAlertas) "Alertas" else "Historial",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            if (soloAlertas) "Avisos importantes del estacionamiento" else "Lo que ha pasado en el estacionamiento",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(16.dp))

        if (lista.isEmpty()) Text("No hay nada todavía")

        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
            items(lista) { item ->
                val esAlerta = item.tipo == "alerta"
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = if (esAlerta) fondoOcupado() else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (esAlerta) textoTarjeta() else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                when (item.tipo) {
                                    "alerta" -> "Alerta"
                                    "barrera" -> "Barrera"
                                    else -> "Evento"
                                },
                                fontWeight = FontWeight.Bold,
                                color = if (esAlerta) textoRojo() else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            Text(item.fecha, fontSize = 11.sp)
                        }
                        Text(item.descripcion, fontSize = 13.sp)
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (item.pendiente) "Se guardará cuando haya internet" else "Guardado",
                                fontSize = 10.sp,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = {
                                // no se borra de verdad: se oculta de la pantalla y queda en la base de datos
                                if (item.pendiente) ColaLocal.ocultar(item.id)
                                else historial.document(item.id).update("oculto", true)
                            }) { Text("Borrar", fontSize = 11.sp) }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        OutlinedButton(onClick = { navController.popBackStack() }, modifier = Modifier.fillMaxWidth()) {
            Text("Regresar al Panel Principal")
        }
    }
}
