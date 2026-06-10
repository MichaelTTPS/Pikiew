package com.example.pikiew.data.repository

import com.example.pikiew.data.model.Chat
import com.example.pikiew.data.model.Mensaje
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.FieldValue
import kotlinx.coroutines.tasks.await

object ChatRepository {

    private val db = FirebaseFirestore.getInstance()

    suspend fun obtenerChats(uid: String): Result<List<Chat>> {
        return try {
            // MEJORA: Obtenemos todos los chats donde el usuario participa
            val result = db.collection("chats")
                .whereArrayContains("participantes", uid)
                .orderBy("ultimaActualizacion", Query.Direction.DESCENDING)
                .get()
                .await()
            
            val todosLosChats = result.toObjects(Chat::class.java)
            
            // FILTRADO LÓGICO: 
            // Si el chat es antiguo (no tiene participantesActivos), se muestra.
            // Si tiene participantesActivos, solo se muestra si el UID está dentro.
            val chatsFiltrados = todosLosChats.filter { chat ->
                chat.participantesActivos.isEmpty() || chat.participantesActivos.contains(uid)
            }
            
            Result.success(chatsFiltrados)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun crearChat(
        vecinoId: String,
        vecinoNombre: String,
        vecinoFotoUrl: String,
        comercioId: String,
        comercioNombre: String,
        comercioFotoUrl: String
    ): Result<String> {
        return try {
            val querySnapshot = db.collection("chats")
                .whereArrayContains("participantes", vecinoId)
                .get()
                .await()
            
            val existente = querySnapshot.toObjects(Chat::class.java)
                .find { it.participantes.contains(comercioId) }

            if (existente != null) {
                // Si el chat existe, nos aseguramos de que el usuario vuelva a estar activo
                db.collection("chats")
                    .document(existente.id)
                    .update("participantesActivos", FieldValue.arrayUnion(vecinoId))
                    .await()
                return Result.success(existente.id)
            }

            val docRef = db.collection("chats").document()
            val chat = Chat(
                id = docRef.id,
                participantes = listOf(vecinoId, comercioId),
                participantesActivos = listOf(vecinoId, comercioId),
                comercioId = comercioId,
                comercioNombre = comercioNombre,
                comercioFotoUrl = comercioFotoUrl,
                vecinoId = vecinoId,
                vecinoNombre = vecinoNombre,
                vecinoFotoUrl = vecinoFotoUrl,
                ultimoMensaje = "",
                ultimaActualizacion = com.google.firebase.Timestamp.now()
            )
            docRef.set(chat).await()
            Result.success(docRef.id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun eliminarChatParaUsuario(chatId: String, uid: String): Result<Unit> {
        return try {
            // Si el campo participantesActivos no existe aún en el documento, lo inicializamos primero
            val doc = db.collection("chats").document(chatId).get().await()
            val chat = doc.toObject(Chat::class.java)
            
            if (chat != null && chat.participantesActivos.isEmpty()) {
                // Es un chat antiguo, ponemos a todos activos menos al que borra
                val nuevosActivos = chat.participantes.filter { it != uid }
                db.collection("chats")
                    .document(chatId)
                    .update("participantesActivos", nuevosActivos)
                    .await()
            } else {
                // Es un chat nuevo, simplemente quitamos al usuario
                db.collection("chats")
                    .document(chatId)
                    .update("participantesActivos", FieldValue.arrayRemove(uid))
                    .await()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun enviarMensaje(chatId: String, mensaje: Mensaje): Result<Unit> {
        return try {
            val mensajeMap = hashMapOf(
                "texto" to mensaje.texto,
                "imagenUrl" to mensaje.imagenUrl,
                "emisorId" to mensaje.emisorId,
                "emisorNombre" to mensaje.emisorNombre,
                "timestamp" to mensaje.timestamp,
                "leido" to mensaje.leido
            )
            db.collection("chats")
                .document(chatId)
                .collection("mensajes")
                .add(mensajeMap)
                .await()

            val doc = db.collection("chats").document(chatId).get().await()
            val chat = doc.toObject(Chat::class.java)
            
            db.collection("chats")
                .document(chatId)
                .update(
                    "ultimoMensaje", if (mensaje.imagenUrl.isNotBlank()) "📷 Foto" else mensaje.texto,
                    "ultimaActualizacion", com.google.firebase.Timestamp.now(),
                    "participantesActivos", chat?.participantes ?: emptyList<String>()
                ).await()

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun escucharMensajes(
        chatId: String,
        onMensajes: (List<Mensaje>) -> Unit
    ) {
        db.collection("chats")
            .document(chatId)
            .collection("mensajes")
            .orderBy("timestamp", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    onMensajes(snapshot.toObjects(Mensaje::class.java))
                }
            }
    }

    suspend fun obtenerChat(chatId: String): Chat? {
        return try {
            val doc = db.collection("chats").document(chatId).get().await()
            doc.toObject(Chat::class.java)
        } catch (e: Exception) {
            null
        }
    }
}
