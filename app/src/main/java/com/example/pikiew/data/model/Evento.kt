package com.example.pikiew.data.model

import com.google.firebase.Timestamp

data class Evento(
    val id: String = "",
    val titulo: String = "",
    val descripcion: String = "",
    val lugar: String = "",
    val imagenUrl: String = "",
    val organizadorId: String = "",
    val organizadorNombre: String = "",
    val municipioId: String = "orduna",
    val fechaEvento: Timestamp = Timestamp.now(),
    val fechaCreacion: Timestamp = Timestamp.now()
)