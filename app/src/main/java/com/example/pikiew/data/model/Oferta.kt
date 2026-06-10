package com.example.pikiew.data.model

import com.google.firebase.Timestamp

data class Oferta(
    val id: String = "",
    val titulo: String = "",
    val descripcion: String = "",
    val precio: Double = 0.0,
    val imagenUrl: String = "",
    val comercioId: String = "",
    val comercioNombre: String = "",
    val fechaCreacion: Timestamp = Timestamp.now(),
    val fechaExpiracion: Timestamp? = null,
    val activa: Boolean = true
)