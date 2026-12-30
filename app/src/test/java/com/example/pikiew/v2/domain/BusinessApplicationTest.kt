package com.example.pikiew.v2.domain

import org.junit.Assert.*
import org.junit.Test

class BusinessApplicationTest {
    private val valid=BusinessDraft("DEMO Comercio",BusinessCategory.OTHER,"Dirección ficticia",true)
    private val fields=mapOf("uid" to "test-user","municipioId" to "orduna","nombre" to valid.name,
        "categoriaId" to "otros","direccion" to valid.address,"declaracionTitular" to true,"estado" to "pendiente")
    @Test fun validatesDraft() {
        assertTrue(valid.isValid())
        assertFalse(valid.copy(name=" ").isValid())
        assertFalse(valid.copy(name="a".repeat(101)).isValid())
        assertFalse(valid.copy(category=null).isValid())
        assertFalse(valid.copy(address=" ").isValid())
        assertFalse(valid.copy(authorized=false).isValid())
    }
    @Test fun stableIdAndSafeComponents() {
        assertEquals("test-user:orduna",businessApplicationId("test-user","orduna"))
        assertTrue(runCatching { businessApplicationId("test/user","orduna") }.isFailure)
        assertTrue(runCatching { businessApplicationId("test-user","../x") }.isFailure)
    }
    @Test fun privateReadAndValidDecision() {
        assertEquals(BusinessStatus.PENDING,decodeBusinessApplication(fields,"test-user","orduna")?.status)
        assertNull(decodeBusinessApplication(fields,"other","orduna"))
        assertNull(decodeBusinessApplication(fields,"test-user","other"))
        assertNull(decodeBusinessApplication(fields+("estado" to "aprobado"),"test-user","orduna"))
        assertEquals(BusinessStatus.APPROVED,decodeBusinessApplication(fields+mapOf("estado" to "aprobado","comercioId" to "shop-id"),"test-user","orduna")?.status)
        assertEquals(BusinessStatus.REJECTED,decodeBusinessApplication(fields+("estado" to "rechazado"),"test-user","orduna")?.status)
    }
}
