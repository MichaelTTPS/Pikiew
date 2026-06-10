package com.example.pikiew.utils

import android.util.Patterns

object ValidationUtils {

    fun isValidEmail(email: String): Boolean {
        return email.isNotBlank() && Patterns.EMAIL_ADDRESS.matcher(email).matches()
    }

    fun isValidPassword(password: String): Boolean {
        return password.length >= 6
    }

    fun isValidPhone(phone: String): Boolean {
        // Validación para teléfonos de España (9 dígitos, empieza por 6, 7, 8 o 9)
        val regex = Regex("^[6789]\\d{8}$")
        return regex.matches(phone)
    }

    fun isValidPrice(price: String): Boolean {
        val p = price.toDoubleOrNull()
        return p != null && p >= 0
    }
}
