package com.example.pikiew.v2.domain

import java.net.URI
import java.time.Instant

internal fun httpsImage(value: Any?): String? {
    val url = (value as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val uri = runCatching { URI(url) }.getOrNull() ?: return null
    return url.takeIf { uri.scheme.equals("https", ignoreCase = true) && uri.host != null && uri.userInfo == null }
}

internal fun safeCatalogId(value: String): Boolean = value.matches(Regex("^[A-Za-z0-9_-]{1,128}$"))

sealed interface CatalogEntry {
    val id: String
    val title: String
    val description: String
    val imageUrl: String?
}

data class Shop(
    override val id: String,
    override val title: String,
    override val description: String,
    override val imageUrl: String?,
    val categoryId: String,
    val address: String
) : CatalogEntry

data class Offer(
    override val id: String,
    override val title: String,
    override val description: String,
    override val imageUrl: String?,
    val shopId: String,
    val priceCents: Long?,
    val percentOff: Long?,
    val startsAt: Instant,
    val endsAt: Instant,
    val conditions: String
) : CatalogEntry

data class LocalEvent(
    override val id: String,
    override val title: String,
    override val description: String,
    override val imageUrl: String?,
    val place: String,
    val startsAt: Instant,
    val endsAt: Instant,
    val organizer: String
) : CatalogEntry

enum class CatalogKind { ALL, SHOPS, OFFERS, EVENTS }

internal fun CatalogEntry.kind() = when (this) {
    is Shop -> CatalogKind.SHOPS
    is Offer -> CatalogKind.OFFERS
    is LocalEvent -> CatalogKind.EVENTS
}

// Document IDs are scoped to a collection; a shop and an offer can share an ID.
internal fun CatalogEntry.key(): String = kind().name + ":" + id

// Store only typed keys, never snapshots of entries. Reopening an existing
// detail returns to it instead of creating a loop between a shop and its offer.
internal fun pushDetail(stack: List<String>, key: String): ArrayList<String> {
    val existing = stack.indexOf(key)
    return ArrayList(if (existing >= 0) stack.take(existing + 1) else stack + key)
}

internal fun popDetail(stack: List<String>): ArrayList<String> = ArrayList(stack.dropLast(1))

data class PublicCatalog(
    val shops: List<Shop>,
    val offers: List<Offer>,
    val events: List<LocalEvent>
) {
    fun visibleAt(now: Instant): PublicCatalog {
        val shopIds = shops.mapTo(hashSetOf()) { it.id }
        return copy(
            shops = shops.sortedBy { it.title.searchKey() },
            offers = offers.filter {
                it.shopId in shopIds && !now.isBefore(it.startsAt) && now.isBefore(it.endsAt)
            }.sortedWith(compareBy<Offer> { it.endsAt }.thenBy { it.id }),
            events = events.filter {
                !it.startsAt.isBefore(now) && now.isBefore(it.endsAt)
            }.sortedWith(compareBy<LocalEvent> { it.startsAt }.thenBy { it.id })
        )
    }

    fun shop(id: String): Shop? = shops.firstOrNull { it.id == id }

    fun shopName(id: String): String? = shop(id)?.title

    // Resolve navigation against the current visibleAt() result, not a saved object.
    fun detail(key: String): CatalogEntry? = matching(CatalogKind.ALL, "").firstOrNull { it.key() == key }

    fun offersForShop(id: String): List<Offer> =
        if (shop(id) == null) emptyList() else offers.filter { it.shopId == id }

    fun matching(kind: CatalogKind, query: String): List<CatalogEntry> {
        val candidates: List<CatalogEntry> = when (kind) {
            CatalogKind.ALL -> shops + offers + events
            CatalogKind.SHOPS -> shops
            CatalogKind.OFFERS -> offers
            CatalogKind.EVENTS -> events
        }
        val key = query.searchKey()
        if (key.isEmpty()) return candidates
        return candidates.filter { entry ->
            val extra = when (entry) {
                is Shop -> listOf(entry.categoryId, entry.address)
                is Offer -> listOfNotNull(shopName(entry.shopId))
                is LocalEvent -> listOf(entry.place, entry.organizer)
            }
            (listOf(entry.title, entry.description) + extra).any { it.searchKey().contains(key) }
        }
    }
}

interface CatalogRepository {
    suspend fun load(municipalityId: String): PublicCatalog
}

// The repository converts Firestore Timestamps to Instants before calling these pure mappers.
object CatalogMapper {
    private fun Map<String, Any>.text(key: String) = (get(key) as? String)?.trim().orEmpty()
    private fun Map<String, Any>.published(id: String) =
        safeCatalogId(id) && this["estado"] == "publicado"

    private fun Map<String, Any>.timestamp(key: String) = get(key) as? Instant
    private fun Map<String, Any>.integer(key: String): Long? =
        when (val value = get(key)) {
            is Long -> value
            is Int -> value.toLong()
            else -> null
        }

    fun shop(id: String, data: Map<String, Any>): Shop? {
        if (!data.published(id)) return null
        val title = data.text("nombre").takeIf { it.isNotEmpty() } ?: return null
        val category = data.text("categoriaId").takeIf { it.isNotEmpty() } ?: return null
        return Shop(id, title, data.text("descripcion"), httpsImage(data["imagenUrl"]),
            category, data.text("direccion"))
    }

    fun offer(id: String, data: Map<String, Any>): Offer? {
        if (!data.published(id)) return null
        val title = data.text("titulo").takeIf { it.isNotEmpty() } ?: return null
        val shopId = data.text("comercioId").takeIf(::safeCatalogId) ?: return null
        val start = data.timestamp("inicio") ?: return null
        val end = data.timestamp("fin") ?: return null
        if (!start.isBefore(end)) return null
        val price = data.integer("precioCentimos")?.takeIf { it >= 0 }
        val discount = data.integer("descuentoPorcentaje")?.takeIf { it in 1L..100L }
        if (price == null && discount == null) return null
        return Offer(id, title, data.text("descripcion"), httpsImage(data["imagenUrl"]),
            shopId, price, discount, start, end, data.text("condiciones"))
    }

    fun event(id: String, data: Map<String, Any>): LocalEvent? {
        if (!data.published(id)) return null
        val title = data.text("titulo").takeIf { it.isNotEmpty() } ?: return null
        val place = data.text("lugar").takeIf { it.isNotEmpty() } ?: return null
        val start = data.timestamp("inicio") ?: return null
        val end = data.timestamp("fin") ?: return null
        if (!start.isBefore(end)) return null
        return LocalEvent(id, title, data.text("descripcion"), httpsImage(data["imagenUrl"]),
            place, start, end, data.text("organizador"))
    }
}
