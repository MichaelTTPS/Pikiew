package com.example.pikiew.v2.domain

import java.time.Instant

enum class FavoriteKind(val firestoreValue: String, val catalogKind: CatalogKind) {
    SHOP("comercio", CatalogKind.SHOPS),
    OFFER("oferta", CatalogKind.OFFERS),
    EVENT("evento", CatalogKind.EVENTS)
}

data class FavoriteKey(val kind: FavoriteKind, val municipalityId: String, val entityId: String) {
    init {
        require(safeCatalogId(municipalityId) && safeCatalogId(entityId))
    }

    val documentId: String get() = "${kind.firestoreValue}:$municipalityId:$entityId"
    val catalogKey: String get() = kind.catalogKind.name + ":" + entityId
}

internal fun CatalogEntry.favoriteKey(municipalityId: String) = FavoriteKey(
    when (this) {
        is Shop -> FavoriteKind.SHOP
        is Offer -> FavoriteKind.OFFER
        is LocalEvent -> FavoriteKind.EVENT
    },
    municipalityId, id
)

data class SavedFavorite(val key: FavoriteKey, val savedAt: Instant)

internal fun decodeFavorite(documentId: String, fields: Map<String, Any?>): SavedFavorite? {
    val kind = FavoriteKind.entries.firstOrNull { it.firestoreValue == fields["tipo"] } ?: return null
    val municipality = (fields["municipioId"] as? String)?.takeIf(::safeCatalogId) ?: return null
    val entity = (fields["entityId"] as? String)?.takeIf(::safeCatalogId) ?: return null
    val date = fields["fecha"] as? Instant ?: return null
    val key = FavoriteKey(kind, municipality, entity)
    if (key.documentId != documentId) return null
    return SavedFavorite(key, date)
}

internal fun Collection<SavedFavorite>.forTown(municipalityId: String, kindFilter: CatalogKind = CatalogKind.ALL): List<SavedFavorite> =
    filter { it.key.municipalityId == municipalityId && (kindFilter == CatalogKind.ALL || it.key.kind.catalogKind == kindFilter) }
        .sortedWith(compareByDescending<SavedFavorite> { it.savedAt }.thenBy { it.key.documentId })

interface FavoritesRepository {
    suspend fun load(uid: String): List<SavedFavorite>
    // Desired state, not a toggle. A retry or two concurrent devices must not
    // create duplicates or change the original saved date.
    suspend fun setSaved(uid: String, key: FavoriteKey, saved: Boolean): SavedFavorite?
}
