package com.example.estacionamiento.vistas

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.example.estacionamiento.datos.ColaLocal
import com.google.firebase.auth.FirebaseAuth

@Composable
fun Login(navController: NavHostController, auth: FirebaseAuth) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    val context = LocalContext.current
    var intentosFallidos by remember { mutableIntStateOf(0) }
    var bloqueadoHasta by remember { mutableLongStateOf(0L) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "Acceso a Estacionamiento\n\nIniciar Sesión",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(32.dp))

            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Correo Electrónico") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Contraseña") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = {
                    val faltan = (bloqueadoHasta - System.currentTimeMillis()) / 1000
                    if (faltan > 0) {
                        Toast.makeText(context, "Demasiados intentos. Espera $faltan s", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    if (email.isBlank() || password.isEmpty()) {
                        Toast.makeText(context, "Ingrese sus credenciales", Toast.LENGTH_SHORT).show()
                        return@Button
                    }

                    auth.signInWithEmailAndPassword(email.trim(), password)
                        .addOnCompleteListener { task ->
                            if (task.isSuccessful) {
                                intentosFallidos = 0
                                ColaLocal.sincronizar()
                                navController.navigate("panel") { popUpTo("login") { inclusive = true } }
                            } else {
                                intentosFallidos++
                                if (intentosFallidos >= 5) {
                                    bloqueadoHasta = System.currentTimeMillis() + 30_000
                                    intentosFallidos = 0
                                }
                                // no digo si fallo el correo o la clave asi no saben que correos existen
                                Toast.makeText(context, "Revise sus credenciales", Toast.LENGTH_SHORT).show()
                            }
                        }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Ingresar")
            }

            TextButton(onClick = { navController.navigate("registrar") }) {
                Text("¿No tienes cuenta?, Regístrate")
            }
        }
    }
}
