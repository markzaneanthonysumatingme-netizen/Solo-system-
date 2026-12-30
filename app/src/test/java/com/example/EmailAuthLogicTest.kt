package com.example

import com.example.data.auth.AuthScreenStep
import com.example.data.auth.EmailAuthManager
import com.example.data.auth.EmailAuthUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class EmailAuthLogicTest {

    @Test
    fun authScreenSteps_onlyIncludeChoiceAndEmail() {
        assertEquals(listOf(AuthScreenStep.CHOICE, AuthScreenStep.EMAIL), AuthScreenStep.entries)
        assertEquals("", EmailAuthUiState().email)
    }

    @Test
    fun emailValidation_checksEmailAndPasswordRules() {
        assertNotNull(EmailAuthManager.validateCredentials("", "secret123", isCreateMode = false))
        assertNotNull(EmailAuthManager.validateCredentials("not-an-email", "secret123", isCreateMode = false))
        assertNotNull(EmailAuthManager.validateCredentials("user@example.com", "", isCreateMode = false))
        assertNotNull(EmailAuthManager.validateCredentials("user@example.com", "12345", isCreateMode = true))
        assertNull(EmailAuthManager.validateCredentials("user@example.com", "123456", isCreateMode = true))
        assertNull(EmailAuthManager.validateCredentials("user@example.com", "pw", isCreateMode = false))
        assertNull(EmailAuthManager.validateEmailOnly("user@example.com"))
    }
}
