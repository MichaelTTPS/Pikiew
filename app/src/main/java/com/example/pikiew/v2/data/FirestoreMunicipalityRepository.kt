package com.example.pikiew.v2.data

import com.example.pikiew.v2.domain.Municipality
import com.example.pikiew.v2.domain.MunicipalityRepository
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await
import java.util.Locale

class FirestoreMunicipalityRepository(
    private val firestore: FirebaseFirestore
) : MunicipalityRepository {
    override suspend fun activeMunicipalities(): List<Municipality> {
        val query = firestore.collection("municipios")
            .whereEqualTo("activo", true)
            .orderBy(FieldPath.documentId())
            .limit(50)
        val municipalities = mutableListOf<Municipality>()
        var cursor: DocumentSnapshot? = null
        do {
            val page = (cursor?.let { query.startAfter(it) } ?: query)
                .get(Source.SERVER)
                .await()
            page.documents.forEach { document ->
                document.data?.let { Municipality.fromFields(document.id, it) }
                    ?.let { municipalities.add(it) }
            }
            cursor = if (page.size() == 50) page.documents.last() else null
        } while (cursor != null)

        return municipalities.distinctBy { it.id }.sortedWith(
            compareBy<Municipality> { it.name.lowercase(Locale.ROOT) }
                .thenBy { it.province.lowercase(Locale.ROOT) }
                .thenBy { it.id }
        )
    }
}
