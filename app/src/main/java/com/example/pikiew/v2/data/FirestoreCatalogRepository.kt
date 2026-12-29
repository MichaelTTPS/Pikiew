package com.example.pikiew.v2.data

import com.example.pikiew.v2.domain.CatalogMapper
import com.example.pikiew.v2.domain.CatalogRepository
import com.example.pikiew.v2.domain.PublicCatalog
import com.example.pikiew.v2.domain.safeCatalogId
import com.google.firebase.Timestamp
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await
import java.time.Instant

class FirestoreCatalogRepository(private val firestore: FirebaseFirestore) : CatalogRepository {
    override suspend fun load(municipalityId: String): PublicCatalog = coroutineScope {
        require(safeCatalogId(municipalityId))
        val town = firestore.collection("municipios").document(municipalityId)
        val shops = async { read(town.collection("comercios"), CatalogMapper::shop) }
        val offers = async { read(town.collection("ofertas"), CatalogMapper::offer) }
        val events = async { read(town.collection("eventos"), CatalogMapper::event) }
        PublicCatalog(shops.await(), offers.await(), events.await())
    }

    private suspend fun <T> read(
        collection: CollectionReference,
        mapper: (String, Map<String, Any>) -> T?
    ): List<T> {
        val query = collection.whereEqualTo("estado", "publicado")
            .orderBy(FieldPath.documentId()).limit(50)
        val values = mutableListOf<T>()
        var cursor: DocumentSnapshot? = null
        do {
            val page = (cursor?.let { query.startAfter(it) } ?: query)
                .get(Source.SERVER).await()
            page.documents.forEach { document ->
                val data = document.data ?: return@forEach
                val fields = data.mapValues { (_, value) ->
                    if (value is Timestamp) Instant.ofEpochSecond(value.seconds, value.nanoseconds.toLong()) else value
                }
                mapper(document.id, fields)?.let(values::add)
            }
            cursor = if (page.size() == 50) page.documents.last() else null
        } while (cursor != null)
        return values
    }
}
