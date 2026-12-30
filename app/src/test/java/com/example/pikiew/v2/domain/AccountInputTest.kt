package com.example.pikiew.v2.domain

import org.junit.Assert.*
import org.junit.Test

class AccountInputTest {
    @Test
    fun registrationRequiresNameAndValidEmail() {
        assertEquals(AccountInputError.NAME, AccountInput.registration("  ", "user@example.com", "example-password", "example-password"))
        assertEquals(AccountInputError.NAME, AccountInput.registration("x".repeat(81), "user@example.com", "example-password", "example-password"))
        assertEquals(AccountInputError.EMAIL, AccountInput.registration("Test", "invalid email", "example-password", "example-password"))
        assertNull(AccountInput.registration("  Test  ", "  user@example.com ", "example-password", "example-password"))
    }

    @Test
    fun newPasswordMustBeLongEnoughAndMatchExactly() {
        assertEquals(AccountInputError.PASSWORD_TOO_SHORT, AccountInput.registration("Test", "user@example.com", "abc", "abc"))
        assertEquals(AccountInputError.PASSWORD_MISMATCH, AccountInput.registration("Test", "user@example.com", "example-password ", "example-password"))
        assertNull(AccountInput.registration("Test", "user@example.com", "example-password ", "example-password "))
    }

    @Test
    fun loginDoesNotRejectExistingShortPasswordsOrTrimThem() {
        assertNull(AccountInput.login("user@example.com", "abc123"))
        assertEquals(AccountInputError.PASSWORD_REQUIRED, AccountInput.login("user@example.com", ""))
        assertEquals(AccountInputError.EMAIL, AccountInput.login("user@@example.com", "example-password"))
    }

    @Test
    fun onlyAValidProfileCanBeDisplayed() {
        assertEquals(AccountProfile("Test", "orduna"), decodeAccountProfile(mapOf("nombre" to " Test ", "municipioPreferido" to "orduna")))
        assertEquals(AccountProfile("Test", null), decodeAccountProfile(mapOf("nombre" to "Test", "municipioPreferido" to null)))
        assertNull(decodeAccountProfile(mapOf("nombre" to "Test")))
        assertNull(decodeAccountProfile(mapOf("nombre" to "Test", "municipioPreferido" to "bad/path")))
        assertNull(decodeAccountProfile(mapOf("nombre" to "", "municipioPreferido" to null)))
    }
}
