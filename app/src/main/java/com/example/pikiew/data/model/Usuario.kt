package com.example.pikiew.data.model

data class Usuario(
    val uid: String = "",
    val nombre: String = "",
    val email: String = "",
    val fotoUrl: String = "",
    val rol: Rol = Rol.VECINO,
    val municipioId: String = "orduna",
    val codigoPostal: String = "",
    val verificado: Boolean = false,
    val fcmToken: String = "",
    val favoritosOfertas: List<String> = emptyList(),
    val favoritosEventos: List<String> = emptyList()
)

enum class Rol {
    VECINO, COMERCIO, AYUNTAMIENTO
}
