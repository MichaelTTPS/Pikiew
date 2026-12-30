package com.example.pikiew.v2.domain

import org.junit.Assert.*
import org.junit.Test

class ManagedBusinessTest {
    private val fields = mapOf("nombre" to "DEMO Panadería", "categoriaId" to "alimentacion",
        "direccion" to "Dirección ficticia", "estado" to "borrador", "descripcion" to "")
    private val member = mapOf("uid" to "user", "municipioId" to "orduna", "comercioId" to "shop",
        "solicitudId" to "user:orduna", "estado" to "aprobado", "permiso" to "propietario")

    @Test fun validOwnerMembershipOnly() {
        assertTrue(approvedBusinessMembership(member,"user","orduna","shop"))
        assertFalse(approvedBusinessMembership(member,"other","orduna","shop"))
        assertFalse(approvedBusinessMembership(member,"user","other","shop"))
        assertFalse(approvedBusinessMembership(member,"user","orduna","other"))
        assertFalse(approvedBusinessMembership(member+("estado" to "revocado"),"user","orduna","shop"))
        assertFalse(approvedBusinessMembership(member+("permiso" to "editor"),"user","orduna","shop"))
        assertFalse(approvedBusinessMembership(member+("solicitudId" to "other:orduna"),"user","orduna","shop"))
    }
    @Test fun decodeExistingDraftWithoutNewOptionalFields() {
        val listing=decodeManagedBusiness("shop","orduna",fields,"123:0")
        assertNotNull(listing)
        assertEquals(BusinessListingDraft("","",""),listing?.listing)
        assertEquals(BusinessCategory.FOOD,listing?.category)
        assertNull(decodeManagedBusiness("shop","orduna",fields+("estado" to "publicado"),"123:0"))
        assertNull(decodeManagedBusiness("shop","orduna",fields+("horario" to 123),"123:0"))
        assertNull(decodeManagedBusiness("shop","orduna",fields,""))
    }
    @Test fun validatesAndNormalizesEditableFields() {
        assertTrue(BusinessListingDraft("Texto","Horario","").isValid())
        val valid=BusinessListingDraft(" Texto "," Horario "," +34 000 000 000 ")
        assertTrue(valid.isValid())
        assertEquals(BusinessListingDraft("Texto","Horario","+34 000 000 000"),valid.normalized())
        assertFalse(valid.copy(description="x".repeat(601)).isValid())
        assertFalse(valid.copy(hours="x".repeat(301)).isValid())
        assertFalse(valid.copy(publicPhone="demo@example.test").isValid())
        assertFalse(valid.copy(publicPhone="+------0").isValid())
        assertFalse(valid.copy(publicPhone="1234567890123456").isValid())
    }
    @Test fun revisionParticipatesInEquality() {
        val listing=requireNotNull(decodeManagedBusiness("shop","orduna",fields,"123:0"))
        assertNotEquals(listing,listing.copy(version="124:0"))
    }
}
