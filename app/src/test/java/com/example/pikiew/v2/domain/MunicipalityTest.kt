package com.example.pikiew.v2.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Test

class MunicipalityTest {
    private val fields = mapOf(
        "nombre" to "Orduña",
        "slug" to "orduna",
        "provincia" to "Bizkaia",
        "zonaHoraria" to "Europe/Madrid",
        "activo" to true
    )

    @Test
    fun acceptsValidActiveMunicipality() {
        val municipality = Municipality.fromFields("orduna", fields)
        assertNotNull(municipality)
        assertEquals("Orduña", municipality?.name)
        assertEquals("orduna", municipality?.id)
    }

    @Test
    fun rejectsInactiveOrIncorrectBooleanType() {
        assertNull(Municipality.fromFields("orduna", fields + ("activo" to false)))
        assertNull(Municipality.fromFields("orduna", fields + ("activo" to "true")))
    }

    @Test
    fun rejectsInvalidOrMissingFields() {
        assertNull(Municipality.fromFields("wrong/id", fields))
        assertNull(Municipality.fromFields("orduna", fields - "nombre"))
        assertNull(Municipality.fromFields("orduna", fields + ("nombre" to 123)))
        assertNull(Municipality.fromFields("orduna", fields + ("provincia" to "  ")))
        assertNull(Municipality.fromFields("orduna", fields + ("zonaHoraria" to "wrong/zone")))
    }

    @Test
    fun searchesIgnoringAccentsCaseAndSpaces() {
        val town = requireNotNull(Municipality.fromFields("orduna", fields))
        val directory = listOf(town)
        assertEquals(directory, directory.matching(" ORDUÑA "))
        assertEquals(directory, directory.matching("orduna"))
        assertEquals(directory, directory.matching("BIZKAIA"))
        assertEquals(directory, directory.matching(""))
        assertEquals(emptyList<Municipality>(), directory.matching("Madrid"))
    }

    @Test
    fun restoresStableIdRatherThanName() {
        val town = requireNotNull(Municipality.fromFields("orduna", fields))
        val duplicateName = town.copy(id = "another-town", province = "Other")
        val directory = listOf(duplicateName, town)
        assertEquals(town, directory.selectedBy("orduna"))
        assertEquals(duplicateName, directory.selectedBy("another-town"))
        assertNull(directory.selectedBy("retired-town"))
        assertNull(directory.selectedBy(null))
    }
}
