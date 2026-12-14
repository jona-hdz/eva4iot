package com.example.estacionamiento.vistas

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.example.estacionamiento.datos.passwordEsSegura
import com.google.firebase.auth.FirebaseAuth

@Composable
fun Perfil(navController: NavHostController, auth: FirebaseAuth) {
    var nuevaPassword by remember { mutableStateOf("") }
    var confirmarPassword by remember { mutableStateOf("") }
    val context = LocalContext.current

    // el correo lo saco de Firebase (antes estaba escrito a mano)
    val correo = auth.currentUser?.email ?: "Sin sesión"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Mi Perfil", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text("Tu cuenta y tu contraseña", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

        Spacer(modifier = Modifier.height(24.dp))

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Correo electrónico:", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(correo, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text(
                    if (auth.currentUser?.isEmailVerified == true) "Correo verificado ✓" else "Correo sin verificar (revisa tu bandeja)",
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "Tu correo y tu contraseña están protegidos y nunca se comparten con el estacionamiento.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        OutlinedTextField(
            value = nuevaPassword,
            onValueChange = { nuevaPassword = it },
            label = { Text("Nueva Contraseña") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        RequisitosPassword(nuevaPassword, correo)

        OutlinedTextField(
            value = confirmarPassword,
            onValueChange = { confirmarPassword = it },
            label = { Text("Confirmar Nueva Contraseña") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = {
                if (!passwordEsSegura(nuevaPassword, correo)) {
                    Toast.makeText(context, "La contraseña no cumple los requisitos", Toast.LENGTH_SHORT).show()
                    return@Button
                }
                if (nuevaPassword != confirmarPassword) {
                    Toast.makeText(context, "Las contraseñas no coinciden", Toast.LENGTH_SHORT).show()
                    return@Button
                }
                auth.currentUser?.updatePassword(nuevaPassword)
                    ?.addOnCompleteListener { task ->
                        if (task.isSuccessful) {
                            Toast.makeText(context, "¡Contraseña actualizada!", Toast.LENGTH_SHORT).show()
                            nuevaPassword = ""
                            confirmarPassword = ""
                        } else {
                            // Firebase pide haber iniciado sesion hace poco para cambiar la clave
                            Toast.makeText(context, "Por seguridad, cierra sesión y vuelve a entrar para cambiarla", Toast.LENGTH_LONG).show()
                        }
                    }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Actualizar Contraseña")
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
