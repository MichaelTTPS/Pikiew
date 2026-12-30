package com.example.pikiew.v2.domain

enum class BusinessCategory(val id: String) {
    FOOD("alimentacion"), HOSPITALITY("hosteleria"), FASHION("moda"),
    BEAUTY("salud_belleza"), SERVICES("servicios"), CULTURE("cultura"), OTHER("otros")
}

enum class BusinessStatus { PENDING, APPROVED, REJECTED }

data class BusinessDraft(
    val name: String, val category: BusinessCategory?, val address: String, val authorized: Boolean
) {
    fun isValid(): Boolean = name.trim().length in 2..100 &&
        address.trim().length in 5..200 && category != null && authorized
}

data class BusinessApplication(
    val name: String, val category: BusinessCategory, val address: String,
    val status: BusinessStatus,
    val commerceId: String? = null
)

internal fun businessApplicationId(uid: String, town: String): String {
    require(safeCatalogId(uid) && safeCatalogId(town))
    return "$uid:$town"
}

internal fun decodeBusinessApplication(
    fields: Map<String, Any?>, uid: String, town: String
): BusinessApplication? {
    if (fields["uid"] != uid || fields["municipioId"] != town) return null
    val name = fields["nombre"] as? String ?: return null
    val address = fields["direccion"] as? String ?: return null
    val category = BusinessCategory.entries.firstOrNull { it.id == fields["categoriaId"] } ?: return null
    if (!BusinessDraft(name, category, address, fields["declaracionTitular"] == true).isValid()) return null
    val status = when (fields["estado"]) {
        "pendiente" -> BusinessStatus.PENDING
        "aprobado" -> BusinessStatus.APPROVED
        "rechazado" -> BusinessStatus.REJECTED
        else -> return null
    }
    if (status == BusinessStatus.APPROVED && !safeCatalogId(fields["comercioId"] as? String ?: "")) return null
    return BusinessApplication(name, category, address, status,
        if (status == BusinessStatus.APPROVED) fields["comercioId"] as String else null)
}

interface BusinessApplicationRepository {
    suspend fun read(identity: AccountIdentity, town: String): BusinessApplication?
    suspend fun submit(identity: AccountIdentity, town: String, draft: BusinessDraft): BusinessApplication
    suspend fun readManagedBusiness(identity: AccountIdentity, town: String): ManagedBusiness
    suspend fun saveManagedBusiness(identity: AccountIdentity, town: String, expected: ManagedBusiness, draft: BusinessListingDraft): ManagedBusiness
}
