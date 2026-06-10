package com.example.pikiew.data.repository

import android.util.Log
import com.example.pikiew.data.model.Oferta
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await

object OfertaRepository {

    private val db = FirebaseFirestore.getInstance()
    private val municipioRef = db.collection("municipios").document("orduna")

    suspend fun obtenerOfertas(): Result<List<Oferta>> {
        return try {
            val result = municipioRef
                .collection("ofertas")
                .orderBy("fechaCreacion", Query.Direction.DESCENDING)
                .get()
                .await()
            
            val ofertas = result.documents.mapNotNull { doc ->
                doc.toObject(Oferta::class.java)?.copy(id = doc.id)
            }
            Result.success(ofertas)
        } catch (e: Exception) {
            Log.e("OfertaRepo", "Error obtenerOfertas: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun obtenerOfertasPorComercio(comercioId: String): Result<List<Oferta>> {
        return try {
            // Intentamos buscar en la colección global de ofertas filtrando por comercioId
            val result = municipioRef
                .collection("ofertas")
                .whereEqualTo("comercioId", comercioId)
                .whereEqualTo("activa", true)
                .get()
                .await()
            
            val ofertas = result.documents.mapNotNull { doc ->
                doc.toObject(Oferta::class.java)?.copy(id = doc.id)
            }
            Result.success(ofertas)
        } catch (e: Exception) {
            Log.e("OfertaRepo", "Error obtenerOfertasPorComercio: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun publicarOferta(oferta: Oferta): Result<String> {
        return try {
            val docRef = municipioRef
                .collection("ofertas")
                .document()
            val ofertaConId = oferta.copy(id = docRef.id)
            docRef.set(ofertaConId).await()
            Result.success(docRef.id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun desactivarOferta(id: String): Result<Unit> {
        return try {
            municipioRef
                .collection("ofertas")
                .document(id)
                .update("activa", false)
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun eliminarOferta(id: String): Result<Unit> {
        Log.d("OfertaRepo", "Intentando eliminar oferta con ID: $id")
        if (id.isBlank()) {
            Log.e("OfertaRepo", "Error: El ID de la oferta está vacío")
            return Result.failure(Exception("ID vacío"))
        }
        return try {
            municipioRef
                .collection("ofertas")
                .document(id)
                .delete()
                .await()
            Log.d("OfertaRepo", "Oferta eliminada con éxito de Firestore")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("OfertaRepo", "Error al eliminar oferta: ${e.message}")
            Result.failure(e)
        }
    }
}
