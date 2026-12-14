package com.example.estacionamiento.ui.theme

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

// Aqui guardo si la app esta en modo oscuro o claro.
// Lo guardo en el celular para que al abrir la app de nuevo se acuerde.
object Tema {
    var oscuro by mutableStateOf(false)

    fun cargar(context: Context) {
        oscuro = context.getSharedPreferences("ajustes", Context.MODE_PRIVATE)
            .getBoolean("modo_oscuro", false)
    }

    fun cambiar(context: Context) {
        oscuro = !oscuro
        context.getSharedPreferences("ajustes", Context.MODE_PRIVATE)
            .edit().putBoolean("modo_oscuro", oscuro).apply()
    }
}

private val ColoresClaros = lightColorScheme(
    primary = AzulBoton,
    onPrimary = Color.White,
    background = Color(0xFFF8F6FC),
    surface = Color(0xFFF8F6FC),
    surfaceVariant = Color(0xFFE2E2EC),
    onSurfaceVariant = Color(0xFF55566A)
)

private val ColoresOscuros = darkColorScheme(
    primary = AzulClaro,
    onPrimary = Color(0xFF1C2747),
    background = Color(0xFF14151A),
    surface = Color(0xFF14151A),
    surfaceVariant = Color(0xFF2A2C36),
    onSurfaceVariant = Color(0xFFC4C5D4)
)

@Composable
fun EstacionamientoTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (Tema.oscuro) ColoresOscuros else ColoresClaros,
        typography = Typography,
        content = content
    )
}
