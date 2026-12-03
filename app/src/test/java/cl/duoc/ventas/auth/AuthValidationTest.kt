package cl.duoc.ventas.auth

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class AuthValidationTest {
    @Test fun validRegistration() { assertNull(AuthValidation.registration("persona@example.test", "ClaveSegura123", "ClaveSegura123", true)) }
    @Test fun requiresConsent() { assertNotNull(AuthValidation.registration("persona@example.test", "ClaveSegura123", "ClaveSegura123", false)) }
    @Test fun rejectsShortPassword() { assertNotNull(AuthValidation.registration("persona@example.test", "1234567", "1234567", true)) }
    @Test fun rejectsMalformedEmail() {
        listOf("", "sin-arroba", "a@b", "a b@ejemplo.cl").forEach { assertFalse(AuthValidation.email(it)) }
    }
    @Test fun rejectsDifferentConfirmation() { assertNotNull(AuthValidation.registration("persona@example.test", "ClaveSegura123", "OtraClave123", true)) }
}
