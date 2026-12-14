package com.example.estacionamiento.ui.theme

import androidx.compose.ui.graphics.Color

// colores base (el azul de los botones es el mismo de mis capturas)
val AzulBoton = Color(0xFF4D5D8C)
val AzulClaro = Color(0xFFB8C4F0)

// Colores de las tarjetas. Uso funciones porque cambian segun el modo oscuro,
// si no en modo oscuro quedaban tarjetas clarisimas con texto blanco y no se leia nada.
fun fondoLibre() = if (Tema.oscuro) Color(0xFF1F3D2E) else Color(0xFFD1E7DD)
fun fondoOcupado() = if (Tema.oscuro) Color(0xFF4D2428) else Color(0xFFF8D7DA)
fun fondoAviso() = if (Tema.oscuro) Color(0xFF4A3F1A) else Color(0xFFFFF3CD)
fun textoTarjeta() = if (Tema.oscuro) Color(0xFFF0F0F0) else Color(0xFF1E1E1E)
fun textoRojo() = if (Tema.oscuro) Color(0xFFFFB4B4) else Color(0xFF842029)
