package com.example.estacionamiento.vistas

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.example.estacionamiento.datos.passwordEsSegura
import com.example.estacionamiento.datos.reglasPassword
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthUserCollisionException

@Composable
fun Registrar(navController: NavHostController, auth: FirebaseAuth) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmar by remember { mutableStateOf("") }
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Registrar",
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

        // la lista de reglas se va marcando mientras escribe
        RequisitosPassword(password, email)

        OutlinedTextField(
            value = confirmar,
            onValueChange = { confirmar = it },
            label = { Text("Repetir contraseña") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = {
                val correo = email.trim()
                if (!correo.contains("@") || !correo.contains(".")) {
                    Toast.makeText(context, "El correo no es válido", Toast.LENGTH_SHORT).show()
                    return@Button
                }
                if (!passwordEsSegura(password, correo)) {
                    Toast.makeText(context, "La contraseña no cumple todos los requisitos", Toast.LENGTH_SHORT).show()
                    return@Button
                }
                if (password != confirmar) {
                    Toast.makeText(context, "Las contraseñas no coinciden", Toast.LENGTH_SHORT).show()
                    return@Button
                }

                // la contraseña no la guardo yo, la guarda Firebase encriptada
                auth.createUserWithEmailAndPassword(correo, password)
                    .addOnCompleteListener { task ->
                        if (task.isSuccessful) {
                            auth.currentUser?.sendEmailVerification()
                            Toast.makeText(context, "Cuenta creada. Revisa tu correo para verificarlo", Toast.LENGTH_LONG).show()
                            navController.navigate("panel") { popUpTo("login") { inclusive = true } }
                        } else if (task.exception is FirebaseAuthUserCollisionException) {
                            // Firebase avisa que ese correo ya tiene cuenta
                            Toast.makeText(context, "Error: usuario ya registrado", Toast.LENGTH_LONG).show()
                        } else {
                            Toast.makeText(context, "No se pudo crear la cuenta, revisa tu internet", Toast.LENGTH_LONG).show()
                        }
                    }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Crear cuenta")
        }

        TextButton(onClick = { navController.popBackStack() }) {
            Text("Ya tengo cuenta, volver al login")
        }
    }
}

@Composable
fun RequisitosPassword(password: String, correo: String) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        for ((regla, cumple) in reglasPassword(password, correo)) {
            Text(
                text = (if (cumple) "✓ " else "✗ ") + regla,
                fontSize = 12.sp,
                color = if (cumple) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
            )
        }
    }
}
