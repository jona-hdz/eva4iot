package com.example.estacionamiento.vistas

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController

@Composable
fun Alertas(navController: NavHostController) {
    Historial(navController, soloAlertas = true)
}
