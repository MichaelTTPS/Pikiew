package com.example.pikiew.v2.data

import com.example.pikiew.v2.domain.AccountIdentity
import com.example.pikiew.v2.domain.BusinessApplication
import com.example.pikiew.v2.domain.BusinessApplicationRepository
import com.example.pikiew.v2.domain.BusinessDraft
import com.example.pikiew.v2.domain.businessApplicationId
import com.example.pikiew.v2.domain.decodeBusinessApplication
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await

class FirestoreBusinessApplicationRepository(
    private val auth: FirebaseAuth, private val firestore: FirebaseFirestore
) : BusinessApplicationRepository {
    private fun requireSession(identity: AccountIdentity) {
        val user = auth.currentUser
        check(identity.emailVerified && user != null &&
            user.uid == identity.uid && user.isEmailVerified && user.email == identity.email)
    }
    private fun reference(identity: AccountIdentity, town: String) =
        firestore.collection("solicitudesComerciales").document(businessApplicationId(identity.uid, town))

    override suspend fun read(identity: AccountIdentity, town: String): BusinessApplication? {
        requireSession(identity)
        val snapshot = reference(identity, town).get(Source.SERVER).await()
        requireSession(identity)
        if (!snapshot.exists()) return null
        return checkNotNull(decodeBusinessApplication(snapshot.data.orEmpty(), identity.uid, town))
    }

    override suspend fun submit(
        identity: AccountIdentity, town: String, draft: BusinessDraft
    ): BusinessApplication {
        requireSession(identity)
        require(draft.isValid())
        val ref = reference(identity, town)
        firestore.runTransaction { transaction ->
            requireSession(identity)
            if (!transaction.get(ref).exists()) {
                transaction.set(ref, mapOf(
                    "uid" to identity.uid, "municipioId" to town,
                    "nombre" to draft.name.trim(), "categoriaId" to checkNotNull(draft.category).id,
                    "direccion" to draft.address.trim(), "contactoEmail" to identity.email,
                    "declaracionTitular" to true, "estado" to "pendiente",
                    "creadoEn" to FieldValue.serverTimestamp(), "actualizadoEn" to FieldValue.serverTimestamp()
                ))
            }
        }.await()
        // Never announce success until the request is confirmed on the server.
        return checkNotNull(read(identity, town))
    }
}
