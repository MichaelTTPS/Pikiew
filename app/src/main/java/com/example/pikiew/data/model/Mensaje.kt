package com.example.pikiew.data.model

import com.google.firebase.Timestamp

data class Mensaje(
    val id: String = "",
    val texto: String = "",
    val imagenUrl: String = "",
    val emisorId: String = "",
    val emisorNombre: String = "",
    val timestamp: Timestamp = Timestamp.now(),
    val leido: Boolean = false
)

data class Chat(
    val id: String = "",
    val participantes: List<String> = emptyList(),
    val participantesActivos: List<String> = emptyList(), // Control de borrado individual
    val comercioId: String = "",
    val comercioNombre: String = "",
    val comercioFotoUrl: String = "",
    val vecinoId: String = "",
    val vecinoNombre: String = "",
    val vecinoFotoUrl: String = "",
    val ultimoMensaje: String = "",
    val ultimaActualizacion: Timestamp = Timestamp.now()
)
