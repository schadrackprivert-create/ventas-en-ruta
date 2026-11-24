package cl.duoc.ventas.auth

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class AuthValidationTest {
    @Test fun validRegistration() { assertNull(AuthValidation.registration("Persona Demo", "persona@example.test", "ClaveSegura123", true)) }
    @Test fun requiresConsent() { assertNotNull(AuthValidation.registration("Persona Demo", "persona@example.test", "ClaveSegura123", false)) }
    @Test fun rejectsShortPassword() { assertNotNull(AuthValidation.registration("Persona Demo", "persona@example.test", "1234567", true)) }
    @Test fun rejectsMalformedEmail() {
        listOf("", "sin-arroba", "a@b", "a b@ejemplo.cl").forEach { assertFalse(AuthValidation.email(it)) }
    }
    @Test fun rejectsBlankName() { assertNotNull(AuthValidation.registration("  ", "persona@example.test", "ClaveSegura123", true)) }
}
