package com.example.pikiew.data.model

import com.google.firebase.Timestamp

data class Noticia(
    val id: String = "",
    val titulo: String = "",
    val contenido: String = "",
    val imagenUrl: String = "",
    val autorId: String = "",
    val autorNombre: String = "",
    val autorFotoUrl: String = "",
    val tipo: TipoNoticia = TipoNoticia.VECINO,
    val municipioId: String = "orduna",
    val fechaCreacion: Timestamp = Timestamp.now()
)

enum class TipoNoticia {
    VECINO, AYUNTAMIENTO
}
