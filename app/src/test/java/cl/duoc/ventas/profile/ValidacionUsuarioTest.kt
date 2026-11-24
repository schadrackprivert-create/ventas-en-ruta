package cl.duoc.ventas.profile

import cl.duoc.ventas.profile.ui.ValidacionUsuario
import org.junit.Assert.*
import org.junit.Test

class ValidacionUsuarioTest {
    @Test fun formularioVacioMuestraTodosLosErrores() {
        val e = ValidacionUsuario.validar("", "", "", "", false, false)
        assertNotNull(e.nombre); assertNotNull(e.correo); assertNotNull(e.clave)
        assertNotNull(e.direccion); assertNotNull(e.aceptaTerminos); assertNotNull(e.fotoUri)
    }
    @Test fun limitesValidosPermitenGuardar() {
        assertFalse(ValidacionUsuario.validar("Ana", "ana@example.test", "123456", "Calle Demo 1", true, true).hayErrores)
    }
    @Test fun espaciosNoCuentanComoNombreODireccion() {
        val e = ValidacionUsuario.validar(" a ", "a@example.test", "123456", "   ", true, true)
        assertNotNull(e.nombre); assertNotNull(e.direccion)
    }
    @Test fun correoIncompletoYClaveCortaSeRechazan() {
        val e = ValidacionUsuario.validar("Ana", "ana@", "12345", "Demo", true, true)
        assertNotNull(e.correo); assertNotNull(e.clave)
    }
    @Test fun fotoYTerminosSonObligatoriosAunqueElTextoSeaValido() {
        val e = ValidacionUsuario.validar("Ana", "ana@example.test", "123456", "Demo", false, false)
        assertNotNull(e.fotoUri); assertNotNull(e.aceptaTerminos)
    }
}
