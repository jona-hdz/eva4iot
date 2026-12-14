package com.example.estacionamiento.datos

fun reglasPassword(password: String, correo: String): List<Pair<String, Boolean>> {
    val usuario = correo.substringBefore("@")
    return listOf(
        "Mínimo 8 caracteres" to (password.length >= 8),
        "Una letra mayúscula" to password.any { it.isUpperCase() },
        "Una letra minúscula" to password.any { it.isLowerCase() },
        "Un número" to password.any { it.isDigit() },
        "Un símbolo (ej: ! @ # $ %)" to password.any { !it.isLetterOrDigit() },
        "No contiene tu correo" to (usuario.length < 3 || !password.contains(usuario, ignoreCase = true))
    )
}

fun passwordEsSegura(password: String, correo: String): Boolean {
    return reglasPassword(password, correo).all { it.second }
}
