package com.example.pikiew.data.repository

import com.example.pikiew.data.model.Rol
import com.example.pikiew.data.model.Usuario
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FieldValue
import kotlinx.coroutines.tasks.await
import com.example.pikiew.utils.Constants

object AuthRepository {

    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()

    suspend fun registrar(
        email: String,
        password: String,
        nombre: String,
        rol: Rol
    ): Result<Usuario> {
        return try {
            val resultado = auth.createUserWithEmailAndPassword(email, password).await()
            val uid = resultado.user?.uid ?: throw Exception("Error al obtener UID")

            val usuario = Usuario(
                uid = uid,
                nombre = nombre,
                email = email,
                rol = rol,
                municipioId = Constants.MUNICIPIO_ID,
                verificado = rol == Rol.VECINO // Vecinos verificados automáticamente
            )

            db.collection("municipios")
                .document(Constants.MUNICIPIO_ID)
                .collection("usuarios")
                .document(uid)
                .set(usuario)
                .await()

            Result.success(usuario)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun login(email: String, password: String): Result<Usuario> {
        return try {
            val resultado = auth.signInWithEmailAndPassword(email, password).await()
            val uid = resultado.user?.uid ?: throw Exception("Error al obtener UID")
            val usuario = obtenerUsuario(uid) ?: throw Exception("Usuario no encontrado")
            Result.success(usuario)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun enviarEmailRecuperacion(email: String): Result<Unit> {
        return try {
            auth.sendPasswordResetEmail(email).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun actualizarFotoPerfil(uid: String, fotoUrl: String): Result<Unit> {
        return try {
            db.collection("municipios")
                .document(Constants.MUNICIPIO_ID)
                .collection("usuarios")
                .document(uid)
                .update("fotoUrl", fotoUrl)
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun toggleFavorito(uid: String, idItem: String, tipo: String): Result<Unit> {
        return try {
            val field = if (tipo == "OFERTA") "favoritosOfertas" else "favoritosEventos"
            val userRef = db.collection("municipios")
                .document(Constants.MUNICIPIO_ID)
                .collection("usuarios")
                .document(uid)
            
            val doc = userRef.get().await()
            val favoritos = doc.get(field) as? List<*> ?: emptyList<String>()
            
            if (favoritos.contains(idItem)) {
                userRef.update(field, FieldValue.arrayRemove(idItem)).await()
            } else {
                userRef.update(field, FieldValue.arrayUnion(idItem)).await()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun guardarFcmToken(uid: String) {
        try {
            com.google.firebase.messaging.FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                db.collection("municipios")
                    .document(Constants.MUNICIPIO_ID)
                    .collection("usuarios")
                    .document(uid)
                    .update("fcmToken", token)
            }
        } catch (e: Exception) {
            // Error al guardar token
        }
    }

    suspend fun obtenerUsuario(uid: String): Usuario? {
        return try {
            val doc = db.collection("municipios")
                .document(Constants.MUNICIPIO_ID)
                .collection("usuarios")
                .document(uid)
                .get()
                .await()
            doc.toObject(Usuario::class.java)
        } catch (e: Exception) {
            null
        }
    }

    suspend fun obtenerComercioDelUsuario(uid: String): com.example.pikiew.data.model.Comercio? {
        return try {
            val result = db.collection("municipios")
                .document(Constants.MUNICIPIO_ID)
                .collection("comercios")
                .whereEqualTo("ownerId", uid)
                .get()
                .await()
            result.toObjects(com.example.pikiew.data.model.Comercio::class.java).firstOrNull()
        } catch (e: Exception) {
            null
        }
    }

    fun cerrarSesion() {
        auth.signOut()
    }

    fun obtenerUidActual(): String? {
        return auth.currentUser?.uid
    }

    fun obtenerEmailActual(): String? {
        return auth.currentUser?.email
    }
}
