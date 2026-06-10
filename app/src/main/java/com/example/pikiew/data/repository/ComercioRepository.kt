package com.example.pikiew.data.repository

import android.util.Log
import com.example.pikiew.data.model.Comercio
import com.example.pikiew.data.model.Oferta
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await

object ComercioRepository {

    private val db = FirebaseFirestore.getInstance()
    private val municipioRef = db.collection("municipios").document("orduna")

    suspend fun obtenerComercios(): Result<List<Comercio>> {
        return try {
            val result = municipioRef
                .collection("comercios")
                .whereEqualTo("verificado", true)
                .get()
                .await()
            Result.success(result.toObjects(Comercio::class.java))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun obtenerComercio(id: String): Result<Comercio> {
        Log.d("ComercioRepo", "obtenerComercio: Buscando ID=$id")
        return try {
            val doc = municipioRef
                .collection("comercios")
                .document(id)
                .get()
                .await()
            
            if (!doc.exists()) {
                Log.e("ComercioRepo", "obtenerComercio: El documento con ID=$id NO existe en Firestore.")
                return Result.failure(Exception("El comercio no existe en la base de datos"))
            }

            val comercio = doc.toObject(Comercio::class.java)
            if (comercio == null) {
                Log.e("ComercioRepo", "obtenerComercio: Error al mapear el documento a la clase Comercio.")
                return Result.failure(Exception("Error al leer los datos del comercio"))
            }

            Log.d("ComercioRepo", "obtenerComercio: Éxito. Nombre=${comercio.nombre}, ownerId=${comercio.ownerId}")
            Result.success(comercio)
        } catch (e: Exception) {
            Log.e("ComercioRepo", "obtenerComercio: Excepción - ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun obtenerOfertas(comercioId: String): Result<List<Oferta>> {
        return try {
            val result = municipioRef
                .collection("comercios")
                .document(comercioId)
                .collection("ofertas")
                .whereEqualTo("activa", true)
                .get()
                .await()
            Result.success(result.toObjects(Oferta::class.java))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun crearComercio(comercio: Comercio): Result<String> {
        return try {
            val docRef = municipioRef
                .collection("comercios")
                .document()
            val comercioConId = comercio.copy(id = docRef.id)
            docRef.set(comercioConId).await()
            Result.success(docRef.id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun actualizarComercio(comercio: Comercio): Result<Unit> {
        return try {
            municipioRef
                .collection("comercios")
                .document(comercio.id)
                .set(comercio)
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
