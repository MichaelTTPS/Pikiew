package com.example.pikiew.data.repository

import android.util.Log
import com.example.pikiew.data.model.Noticia
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await

object NoticiaRepository {

    private val db = FirebaseFirestore.getInstance()
    private val municipioRef = db.collection("municipios").document("orduna")

    suspend fun obtenerNoticias(): Result<List<Noticia>> {
        return try {
            val result = municipioRef
                .collection("noticias")
                .orderBy("fechaCreacion", Query.Direction.DESCENDING)
                .get()
                .await()
            
            val noticias = result.documents.mapNotNull { doc ->
                doc.toObject(Noticia::class.java)?.copy(id = doc.id)
            }
            Result.success(noticias)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun obtenerNoticia(id: String): Result<Noticia> {
        return try {
            val doc = municipioRef
                .collection("noticias")
                .document(id)
                .get()
                .await()
            val noticia = doc.toObject(Noticia::class.java)?.copy(id = doc.id)
                ?: throw Exception("Noticia no encontrada")
            Result.success(noticia)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun publicarNoticia(noticia: Noticia): Result<String> {
        return try {
            val docRef = municipioRef
                .collection("noticias")
                .document()
            val noticiaConId = noticia.copy(id = docRef.id)
            docRef.set(noticiaConId).await()
            Result.success(docRef.id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun eliminarNoticia(id: String): Result<Unit> {
        Log.d("NoticiaRepo", "Intentando eliminar noticia con ID: $id")
        if (id.isBlank()) {
            Log.e("NoticiaRepo", "Error: El ID de la noticia está vacío")
            return Result.failure(Exception("ID vacío"))
        }
        return try {
            municipioRef
                .collection("noticias")
                .document(id)
                .delete()
                .await()
            Log.d("NoticiaRepo", "Noticia eliminada con éxito de Firestore")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("NoticiaRepo", "Error al eliminar noticia: ${e.message}")
            Result.failure(e)
        }
    }
}
