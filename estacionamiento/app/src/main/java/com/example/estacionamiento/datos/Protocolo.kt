package com.example.estacionamiento.datos

object Protocolo {

    fun checksum(texto: String): Int {
        var cs = 0
        for (letra in texto) {
            cs = cs xor letra.code
        }
        return cs and 0xFF
    }

    // arma el mensaje listo para mandar
    fun armar(contenido: String): String {
        return "\$" + contenido + "*" + "%02X".format(checksum(contenido))
    }

    // devuelve el contenido si el mensaje llego bien o null si llego dañado
    fun leer(linea: String): String? {
        val texto = linea.trim()
        val asterisco = texto.lastIndexOf('*')
        if (!texto.startsWith("\$") || asterisco < 0) return null

        val contenido = texto.substring(1, asterisco)
        val csRecibido = texto.substring(asterisco + 1).toIntOrNull(16) ?: return null

        return if (csRecibido == checksum(contenido)) contenido else null
    }
}
