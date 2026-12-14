package com.example.estacionamiento

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.estacionamiento.datos.Avisos
import com.example.estacionamiento.datos.ColaLocal
import com.example.estacionamiento.datos.Dispositivo
import com.example.estacionamiento.datos.Lugares
import com.example.estacionamiento.datos.VigilanteAvisos
import com.example.estacionamiento.ui.theme.EstacionamientoTheme
import com.example.estacionamiento.ui.theme.Tema
import com.example.estacionamiento.vistas.*
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {

    private lateinit var auth: FirebaseAuth

    // para pedir permiso de notificaciones
    private val pedirPermiso = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        auth = Firebase.auth
        ColaLocal.iniciar(applicationContext)
        Tema.cargar(applicationContext)
        Avisos.crearCanal(applicationContext)

        if (Build.VERSION.SDK_INT >= 33) {
            pedirPermiso.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        val inicio = if (auth.currentUser != null) "panel" else "login"

        setContent {
            EstacionamientoTheme {
                val navController = rememberNavController()

                var usuario by remember { mutableStateOf(auth.currentUser?.uid) }
                DisposableEffect(Unit) {
                    val escucha = FirebaseAuth.AuthStateListener { usuario = it.currentUser?.uid }
                    auth.addAuthStateListener(escucha)
                    onDispose { auth.removeAuthStateListener(escucha) }
                }

                if (usuario != null) {
                    key(usuario) {
                        DisposableEffect(Unit) {
                            Lugares.escuchar()
                            onDispose { Lugares.dejarDeEscuchar() }
                        }
                        VigilanteAvisos()
                    }
                }

                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    Box(modifier = Modifier.padding(innerPadding)) {
                        NavHost(navController = navController, startDestination = inicio) {
                            composable("login") { Login(navController, auth) }
                            composable("registrar") { Registrar(navController, auth) }
                            composable("panel") { Panel(navController, auth) }
                            composable("conectar") { ConectarDispositivo(navController) }
                            composable("historial") { Historial(navController) }
                            composable("alertas") { Alertas(navController) }
                            composable("perfil") { Perfil(navController, auth) }
                            composable("mi_estacionamiento") { MiEstacionamiento(navController) }

                            composable("estacionamientos") { Estacionamientos(navController) }
                        }
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        Dispositivo.reanudar()
    }

    override fun onStop() {
        super.onStop()
        Dispositivo.pausar()
    }
}
