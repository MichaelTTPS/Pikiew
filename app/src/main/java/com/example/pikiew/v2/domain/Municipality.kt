package com.example.pikiew.v2.domain

import java.text.Normalizer
import java.time.ZoneId
import java.util.Locale

data class Municipality(
    val id: String,
    val name: String,
    val slug: String,
    val province: String,
    val timeZone: String,
    val imageUrl: String? = null
) {
    companion object {
        private val idPattern = Regex("^[A-Za-z0-9_-]{1,128}$")

        fun fromFields(id: String, fields: Map<String, Any>): Municipality? {
            if (!idPattern.matches(id) || fields["activo"] != true) return null
            val name = (fields["nombre"] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            val slug = (fields["slug"] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            val province = (fields["provincia"] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            val timeZone = (fields["zonaHoraria"] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            if (runCatching { ZoneId.of(timeZone) }.isFailure) return null
            return Municipality(id, name, slug, province, timeZone, httpsImage(fields["imagenUrl"]))
        }
    }
}

internal fun String.searchKey(): String =
    Normalizer.normalize(trim(), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
        .lowercase(Locale.ROOT)

fun List<Municipality>.matching(query: String): List<Municipality> {
    val key = query.searchKey()
    return if (key.isEmpty()) this else filter {
        it.name.searchKey().contains(key) || it.province.searchKey().contains(key) ||
            it.slug.searchKey().contains(key)
    }
}

fun List<Municipality>.selectedBy(id: String?): Municipality? = firstOrNull { it.id == id }

interface MunicipalityRepository {
    suspend fun activeMunicipalities(): List<Municipality>
}

interface MunicipalitySelectionStore {
    suspend fun read(): String?
    suspend fun save(id: String)
    suspend fun clear()
}
