package com.example.pikiew.data.model

data class Comercio(
    val id: String = "",
    val nombre: String = "",
    val descripcion: String = "",
    val categoria: String = "",
    val direccion: String = "",
    val telefono: String = "",
    val horario: String = "",
    val imagenUrl: String = "",
    val ownerId: String = "",
    val municipioId: String = "orduna",
    val verificado: Boolean = false,
    val isPremium: Boolean = true
)