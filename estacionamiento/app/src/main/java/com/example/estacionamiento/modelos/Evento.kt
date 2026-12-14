package com.example.estacionamiento.modelos

data class Evento(
    val id: String = "",
    val tipo: String = "evento",
    val descripcion: String = "",
    val fecha: String = "",
    val pendiente: Boolean = false
)
