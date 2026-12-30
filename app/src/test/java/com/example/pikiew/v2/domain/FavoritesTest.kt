package com.example.pikiew.v2.domain

import org.junit.Assert.*
import org.junit.Test
import java.time.Instant

class FavoritesTest {
    private val now = Instant.parse("2026-12-30T12:00:00Z")

    @Test
    fun keySeparatesKindAndMunicipalityEvenWithIdenticalEntityIds() {
        val shop = FavoriteKey(FavoriteKind.SHOP, "orduna", "same")
        val offer = FavoriteKey(FavoriteKind.OFFER, "orduna", "same")
        val other = FavoriteKey(FavoriteKind.SHOP, "amurrio", "same")
        assertEquals(3, setOf(shop.documentId, offer.documentId, other.documentId).size)
        assertEquals("comercio:orduna:same", shop.documentId)
        assertEquals("SHOPS:same", shop.catalogKey)
        assertEquals("OFFERS:same", offer.catalogKey)
    }

    @Test
    fun decoderRejectsMalformedAndInconsistentReferences() {
        val fields = mapOf("tipo" to "comercio", "municipioId" to "orduna", "entityId" to "shop", "fecha" to now)
        assertNotNull(decodeFavorite("comercio:orduna:shop", fields))
        assertNull(decodeFavorite("comercio:orduna:other", fields))
        assertNull(decodeFavorite("comercio:orduna:shop", fields + ("entityId" to "bad/path")))
        assertNull(decodeFavorite("comercio:orduna:shop", fields - "fecha"))
        assertNull(decodeFavorite("comercio:orduna:shop", fields + ("tipo" to "admin")))
    }

    @Test
    fun localCollectionFiltersByTownAndKindAndSortsNewestFirst() {
        val a = SavedFavorite(FavoriteKey(FavoriteKind.SHOP, "orduna", "a"), now)
        val b = SavedFavorite(FavoriteKey(FavoriteKind.OFFER, "orduna", "b"), now.plusSeconds(5))
        val c = SavedFavorite(FavoriteKey(FavoriteKind.SHOP, "otro", "a"), now.plusSeconds(10))
        val items = listOf(a, c, b)
        assertEquals(listOf(b, a), items.forTown("orduna"))
        assertEquals(listOf(a), items.forTown("orduna", CatalogKind.SHOPS))
        assertEquals(listOf(b), items.forTown("orduna", CatalogKind.OFFERS))
        assertEquals(listOf(c), items.forTown("otro"))
        assertTrue(items.forTown("orduna", CatalogKind.EVENTS).isEmpty())
    }

    @Test
    fun referencesDoNotRecreateRetiredOrExpiredCatalogObjects() {
        val shop = Shop("shop", "Shop", "", null, "category", "")
        val offer = Offer("offer", "Offer", "", null, shop.id, 100, null, now.minusSeconds(3600), now, "")
        val record = SavedFavorite(offer.favoriteKey("orduna"), now.minusSeconds(10))
        val catalog = PublicCatalog(listOf(shop), listOf(offer), emptyList()).visibleAt(now)
        assertNull(catalog.detail(record.key.catalogKey))
        assertEquals(record, listOf(record).forTown("orduna").single())
    }
}
