package com.example.pikiew.data.repository

import com.example.pikiew.data.model.Evento
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await

object EventoRepository {

    private val db = FirebaseFirestore.getInstance()
    private val municipioRef = db.collection("municipios").document("orduna")

    suspend fun obtenerEventos(): Result<List<Evento>> {
        return try {
            val result = municipioRef
                .collection("eventos")
                .orderBy("fechaEvento", Query.Direction.DESCENDING)
                .get()
                .await()
            
            val eventos = result.documents.mapNotNull { doc ->
                doc.toObject(Evento::class.java)?.copy(id = doc.id)
            }
            Result.success(eventos)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun obtenerEvento(id: String): Result<Evento> {
        return try {
            val doc = municipioRef
                .collection("eventos")
                .document(id)
                .get()
                .await()
            val evento = doc.toObject(Evento::class.java)?.copy(id = doc.id)
                ?: throw Exception("Evento no encontrado")
            Result.success(evento)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun publicarEvento(evento: Evento): Result<String> {
        return try {
            val docRef = municipioRef
                .collection("eventos")
                .document()
            val eventoConId = evento.copy(id = docRef.id)
            docRef.set(eventoConId).await()
            Result.success(docRef.id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun eliminarEvento(id: String): Result<Unit> {
        return try {
            municipioRef
                .collection("eventos")
                .document(id)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
