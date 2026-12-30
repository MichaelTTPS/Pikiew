package com.example.pikiew.v2.data

import com.example.pikiew.v2.domain.AccountIdentity
import com.example.pikiew.v2.domain.BusinessApplication
import com.example.pikiew.v2.domain.BusinessApplicationRepository
import com.example.pikiew.v2.domain.BusinessDraft
import com.example.pikiew.v2.domain.businessApplicationId
import com.example.pikiew.v2.domain.decodeBusinessApplication
import com.example.pikiew.v2.domain.ManagedBusiness
import com.example.pikiew.v2.domain.BusinessListingDraft
import com.example.pikiew.v2.domain.BusinessEditConflictException
import com.example.pikiew.v2.domain.BusinessAccessException
import com.example.pikiew.v2.domain.approvedBusinessMembership
import com.example.pikiew.v2.domain.decodeManagedBusiness
import com.example.pikiew.v2.domain.BusinessStatus
import com.google.firebase.firestore.DocumentSnapshot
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

    private fun memberReference(identity: AccountIdentity, town: String) =
        firestore.collection("comercioMiembros").document(businessApplicationId(identity.uid, town))

    private fun shopReference(town: String, shop: String) =
        firestore.collection("municipios").document(town).collection("comercios").document(shop)

    private fun requireApproval(application: BusinessApplication?): String {
        if (application?.status != BusinessStatus.APPROVED) throw BusinessAccessException()
        return application.commerceId ?: throw BusinessAccessException()
    }

    private fun managed(snapshot: DocumentSnapshot, town: String): ManagedBusiness {
        val timestamp = snapshot.getTimestamp("actualizadoEn") ?: throw BusinessAccessException()
        return decodeManagedBusiness(snapshot.id, town, snapshot.data.orEmpty(),
            "${timestamp.seconds}:${timestamp.nanoseconds}") ?: throw BusinessAccessException()
    }

    override suspend fun readManagedBusiness(identity: AccountIdentity, town: String): ManagedBusiness {
        requireSession(identity)
        val shop = requireApproval(read(identity, town))
        val member = memberReference(identity, town).get(Source.SERVER).await()
        requireSession(identity)
        if (!approvedBusinessMembership(member.data.orEmpty(), identity.uid, town, shop)) throw BusinessAccessException()
        val snapshot = shopReference(town, shop).get(Source.SERVER).await()
        requireSession(identity)
        return managed(snapshot, town)
    }

    override suspend fun saveManagedBusiness(
        identity: AccountIdentity, town: String, expected: ManagedBusiness, draft: BusinessListingDraft
    ): ManagedBusiness {
        requireSession(identity)
        require(town == expected.townId && draft.isValid())
        val normalized = draft.normalized()
        val appRef = reference(identity, town)
        val memberRef = memberReference(identity, town)
        firestore.runTransaction { transaction ->
            requireSession(identity)
            val application = decodeBusinessApplication(transaction.get(appRef).data.orEmpty(), identity.uid, town)
            val shop = requireApproval(application)
            if (shop != expected.id) throw BusinessAccessException()
            val member = transaction.get(memberRef)
            if (!approvedBusinessMembership(member.data.orEmpty(), identity.uid, town, shop)) throw BusinessAccessException()
            val shopRef = shopReference(town, shop)
            val current = managed(transaction.get(shopRef), town)
            if (current != expected) throw BusinessEditConflictException()
            transaction.update(shopRef, mapOf(
                "descripcion" to normalized.description,
                "horario" to normalized.hours,
                "telefonoPublico" to normalized.publicPhone,
                "actualizadoEn" to FieldValue.serverTimestamp()
            ))
        }.await()
        val confirmed = readManagedBusiness(identity, town)
        if (confirmed.id != expected.id || confirmed.listing != normalized) throw BusinessEditConflictException()
        return confirmed
    }
}
