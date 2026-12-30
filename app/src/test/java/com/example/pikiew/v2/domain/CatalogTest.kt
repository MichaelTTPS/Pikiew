package com.example.pikiew.v2.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

class CatalogTest {
    private val now = Instant.parse("2026-12-30T12:00:00Z")
    private val before = now.minusSeconds(3600)
    private val after = now.plusSeconds(3600)
    private val shop = Shop("shop-a", "Panadería de prueba", "", null, "alimentacion", "Calle de prueba")
    private val offer = Offer("offer-a", "Desayuno de prueba", "", null, shop.id, 350, null, before, after, "")
    private val event = LocalEvent("event-a", "Mercado de prueba", "", null, "Plaza de prueba", after, after.plusSeconds(3600), "")

    @Test
    fun onlyCurrentOffersFromPublishedShopsAreVisible() {
        val catalog = PublicCatalog(listOf(shop), listOf(
            offer,
            offer.copy(id = "expired", endsAt = now),
            offer.copy(id = "future", startsAt = after, endsAt = after.plusSeconds(3600)),
            offer.copy(id = "orphan", shopId = "not-published"),
            offer.copy(id = "starts-now", startsAt = now)
        ), emptyList())
        assertEquals(listOf("offer-a", "starts-now"), catalog.visibleAt(now).offers.map { it.id })
        // At the exact transition the old offers expire and the scheduled offer starts.
        assertEquals(listOf("offer-a", "starts-now"), catalog.visibleAt(after.minusNanos(1)).offers.map { it.id })
        assertEquals(listOf("future"), catalog.visibleAt(after).offers.map { it.id })
        assertEquals(emptyList<Offer>(), catalog.visibleAt(after.plusSeconds(3600)).offers)
    }

    @Test
    fun upcomingEventsAreChronologicalAndExcludePast() {
        val later = event.copy(id = "later", startsAt = after.plusSeconds(3600), endsAt = after.plusSeconds(7200))
        val past = event.copy(id = "past", startsAt = before, endsAt = now)
        val catalog = PublicCatalog(emptyList(), emptyList(), listOf(later, past, event))
        assertEquals(listOf("event-a", "later"), catalog.visibleAt(now).events.map { it.id })
    }

    @Test
    fun searchMatchesAccentsCategoryAndRelatedShop() {
        val catalog = PublicCatalog(listOf(shop), listOf(offer), listOf(event)).visibleAt(now)
        assertEquals(listOf(shop), catalog.matching(CatalogKind.SHOPS, "PANADERIA"))
        assertEquals(listOf(shop), catalog.matching(CatalogKind.SHOPS, "alimentación"))
        assertEquals(listOf(offer), catalog.matching(CatalogKind.OFFERS, "panaderia"))
        assertEquals(listOf(event), catalog.matching(CatalogKind.EVENTS, "plaza"))
        assertEquals(emptyList<CatalogEntry>(), catalog.matching(CatalogKind.EVENTS, "panaderia"))
    }

    @Test
    fun mapperRejectsDraftsInvalidIdsAndMissingFields() {
        val valid = mapOf("nombre" to "Comercio de prueba", "categoriaId" to "alimentacion", "estado" to "publicado")
        assertNotNull(CatalogMapper.shop("valid-id", valid))
        assertNull(CatalogMapper.shop("valid-id", valid + ("estado" to "borrador")))
        assertNull(CatalogMapper.shop("bad/id", valid))
        assertNull(CatalogMapper.shop("valid-id", valid - "categoriaId"))
        assertNull(CatalogMapper.event("event-a", mapOf("titulo" to "Sin fecha", "estado" to "publicado")))
    }

    @Test
    fun mapperValidatesIntegerPricesPercentagesAndDateRange() {
        val fields = mapOf(
            "titulo" to "Oferta de prueba", "comercioId" to shop.id, "estado" to "publicado",
            "inicio" to before, "fin" to after, "precioCentimos" to 350L
        )
        assertEquals(350L, CatalogMapper.offer("offer-a", fields)?.priceCents)
        assertNull(CatalogMapper.offer("offer-a", fields + ("precioCentimos" to 3.5)))
        assertNull(CatalogMapper.offer("offer-a", fields + ("precioCentimos" to -1)))
        assertNull(CatalogMapper.offer("offer-a", fields + ("fin" to before)))
        assertNull(CatalogMapper.offer("offer-a", (fields - "precioCentimos") + ("descuentoPorcentaje" to 101L)))
        assertEquals(15L, CatalogMapper.offer("offer-a",
            (fields - "precioCentimos") + ("descuentoPorcentaje" to 15L))?.percentOff)
    }

    @Test
    fun imageUrlMustBeHttpsAndOptional() {
        assertEquals("https://example.com/image.jpg", httpsImage("https://example.com/image.jpg"))
        assertNull(httpsImage("http://example.com/image.jpg"))
        assertNull(httpsImage("https://user@example.com/image.jpg"))
        assertNull(httpsImage("file:///data/example.jpg"))
        assertNull(httpsImage(null))
    }
    @Test
    fun detailKeysDistinguishCollectionsAndResolveOnlyVisibleEntries() {
        val sameIdOffer = offer.copy(id = shop.id)
        val sameIdEvent = event.copy(id = shop.id)
        val catalog = PublicCatalog(listOf(shop), listOf(sameIdOffer), listOf(sameIdEvent))
        val visible = catalog.visibleAt(now)
        assertEquals(shop, visible.detail(shop.key()))
        assertEquals(sameIdOffer, visible.detail(sameIdOffer.key()))
        assertEquals(sameIdEvent, visible.detail(sameIdEvent.key()))
        assertNull(visible.detail("ALL:" + shop.id))
        assertNull(visible.detail("SHOPS:missing"))
        assertNull(catalog.visibleAt(after).detail(sameIdOffer.key()))
        assertNull(catalog.visibleAt(after.plusSeconds(1)).detail(sameIdEvent.key()))
        assertNull(catalog.copy(shops = emptyList()).visibleAt(now).detail(sameIdOffer.key()))
    }

    @Test
    fun shopOffersUseOnlyTheCurrentCatalogAndExactShopId() {
        val otherShop = shop.copy(id = "shop-b")
        val unrelated = offer.copy(id = "unrelated", shopId = otherShop.id)
        val expired = offer.copy(id = "expired", endsAt = now)
        val future = offer.copy(id = "future", startsAt = after, endsAt = after.plusSeconds(3600))
        val visible = PublicCatalog(
            listOf(shop, otherShop), listOf(unrelated, expired, offer, future), emptyList()
        ).visibleAt(now)
        assertEquals(listOf(offer), visible.offersForShop(shop.id))
        assertEquals(listOf(unrelated), visible.offersForShop(otherShop.id))
        assertEquals(emptyList<Offer>(), visible.offersForShop("unknown"))
        assertEquals(shop, visible.shop(offer.shopId))
    }

    @Test
    fun detailNavigationReturnsToPreviousEntryAndAvoidsCycles() {
        val start = pushDetail(emptyList(), offer.key())
        val linkedShop = pushDetail(start, shop.key())
        assertEquals(listOf(offer.key(), shop.key()), linkedShop)
        assertEquals(start, popDetail(linkedShop))
        assertEquals(start, pushDetail(linkedShop, offer.key()))
        assertEquals(linkedShop, pushDetail(linkedShop, shop.key()))
        assertEquals(emptyList<String>(), popDetail(start))
        assertEquals(listOf(offer.key()), start)
    }
}
