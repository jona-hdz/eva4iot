package com.example.estacionamiento.datos

import android.util.Base64
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

object Cifrado {

    private val clave = SecretKeySpec("EstacionaKey2026".toByteArray(), "AES")
    private val azar = SecureRandom()

    fun cifrar(texto: String): String {
        val iv = ByteArray(16)
        azar.nextBytes(iv)

        val aes = Cipher.getInstance("AES/CBC/PKCS5Padding")
        aes.init(Cipher.ENCRYPT_MODE, clave, IvParameterSpec(iv))
        val cifrado = aes.doFinal(texto.toByteArray())

        return Base64.encodeToString(iv + cifrado, Base64.NO_WRAP)
    }

    // devuelve null si el mensaje no se puede descifrar
    fun descifrar(texto: String): String? {
        return try {
            val datos = Base64.decode(texto.trim(), Base64.DEFAULT)
            val iv = datos.copyOfRange(0, 16)
            val cifrado = datos.copyOfRange(16, datos.size)

            val aes = Cipher.getInstance("AES/CBC/PKCS5Padding")
            aes.init(Cipher.DECRYPT_MODE, clave, IvParameterSpec(iv))
            String(aes.doFinal(cifrado))
        } catch (e: Exception) {
            null
        }
    }
}
