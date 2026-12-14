package com.example.estacionamiento.modelos

data class Estacionamiento(
    val id: String = "",
    val codigo: String = "",
    val zona: String = "",
    val ocupado: Boolean = false,
    val conSensor: Boolean = false,
    val reservadoPor: String = "",
    val reservadoHasta: Long = 0,
    val usadoPor: String = "",
    val ocupadoDesde: Long = 0
)
