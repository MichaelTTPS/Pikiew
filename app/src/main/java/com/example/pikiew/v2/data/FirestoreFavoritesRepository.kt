package com.example.pikiew.v2.data

import com.example.pikiew.v2.domain.FavoriteKey
import com.example.pikiew.v2.domain.FavoritesRepository
import com.example.pikiew.v2.domain.SavedFavorite
import com.example.pikiew.v2.domain.decodeFavorite
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await
import java.time.Instant

class FirestoreFavoritesRepository(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore
) : FavoritesRepository {
    private fun requireOwner(uid: String) {
        check(auth.currentUser?.let { it.uid == uid && it.isEmailVerified } == true)
    }

    private fun collection(uid: String) = firestore.collection("usuarios").document(uid).collection("guardados")

    private fun decode(snapshot: DocumentSnapshot): SavedFavorite? {
        val fields = snapshot.data?.mapValues { (_, value) ->
            if (value is Timestamp) Instant.ofEpochSecond(value.seconds, value.nanoseconds.toLong()) else value
        } ?: return null
        return decodeFavorite(snapshot.id, fields)
    }

    override suspend fun load(uid: String): List<SavedFavorite> {
        requireOwner(uid)
        // The security rules require every list query to have a limit <= 50.
        val query = collection(uid).orderBy(FieldPath.documentId()).limit(50)
        val results = linkedMapOf<FavoriteKey, SavedFavorite>()
        var cursor: DocumentSnapshot? = null
        do {
            requireOwner(uid)
            val page = (cursor?.let { query.startAfter(it) } ?: query).get(Source.SERVER).await()
            requireOwner(uid)
            page.documents.forEach { document ->
                val favorite = decode(document)
                if (favorite != null) results[favorite.key] = favorite
            }
            cursor = if (page.size() == 50) page.documents.last() else null
        } while (cursor != null)
        return results.values.toList()
    }

    override suspend fun setSaved(uid: String, key: FavoriteKey, saved: Boolean): SavedFavorite? {
        requireOwner(uid)
        val ref = collection(uid).document(key.documentId)
        // A transaction fails offline rather than accepting a queued local write.
        firestore.runTransaction { transaction ->
            requireOwner(uid)
            val existing = transaction.get(ref)
            if (saved && !existing.exists()) {
                transaction.set(ref, mapOf(
                    "tipo" to key.kind.firestoreValue,
                    "municipioId" to key.municipalityId,
                    "entityId" to key.entityId,
                    "fecha" to FieldValue.serverTimestamp()
                ))
            } else if (!saved && existing.exists()) {
                transaction.delete(ref)
            }
            Unit
        }.await()
        requireOwner(uid)
        val snapshot = ref.get(Source.SERVER).await()
        requireOwner(uid)
        // A concurrent removal is an authoritative absent result, not a saved item.
        if (!snapshot.exists()) return null
        return decode(snapshot) ?: error("Invalid saved document")
    }
}
