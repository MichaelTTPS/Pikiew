package com.example.pikiew.v2.domain

data class BusinessListingDraft(
    val description: String, val hours: String, val publicPhone: String
) {
    fun normalized() = copy(description = description.trim(), hours = hours.trim(), publicPhone = publicPhone.trim())
    fun isValid(): Boolean {
        val d = normalized()
        return d.description.length <= 600 && d.hours.length <= 300 &&
            (d.publicPhone.isEmpty() || (d.publicPhone.length <= 24 &&
                d.publicPhone.matches(Regex("^[+]?([ ()-]*[0-9]){6,15}[ ()-]*$"))))
    }
}

data class ManagedBusiness(
    val id: String, val townId: String, val name: String, val category: BusinessCategory,
    val address: String, val listing: BusinessListingDraft, val version: String
)

class BusinessEditConflictException : Exception()
class BusinessAccessException : Exception()

internal fun approvedBusinessMembership(fields: Map<String, Any?>, uid: String, town: String, shop: String): Boolean =
    safeCatalogId(uid) && safeCatalogId(town) && safeCatalogId(shop) &&
        fields["uid"] == uid && fields["municipioId"] == town &&
        fields["comercioId"] == shop && fields["solicitudId"] == businessApplicationId(uid, town) &&
        fields["estado"] == "aprobado" && fields["permiso"] == "propietario"

internal fun decodeManagedBusiness(id: String, town: String, fields: Map<String, Any?>, version: String): ManagedBusiness? {
    if (!safeCatalogId(id) || !safeCatalogId(town) || fields["estado"] != "borrador" || version.isBlank()) return null
    val name = fields["nombre"] as? String ?: return null
    val address = fields["direccion"] as? String ?: return null
    val category = BusinessCategory.entries.firstOrNull { it.id == fields["categoriaId"] } ?: return null
    if (!BusinessDraft(name, category, address, true).isValid()) return null
    fun optional(key: String): String? = if (!fields.containsKey(key)) "" else fields[key] as? String
    val listing = BusinessListingDraft(optional("descripcion") ?: return null,
        optional("horario") ?: return null, optional("telefonoPublico") ?: return null)
    if (!listing.isValid()) return null
    return ManagedBusiness(id, town, name, category, address, listing, version)
}
