package cl.duoc.ventas.profile.ui

import android.net.Uri

data class UsuarioUiState(
    val nombre: String = "", val correo: String = "", val clave: String = "",
    val direccion: String = "", val aceptaTerminos: Boolean = false,
    val fotoUri: Uri? = null, val modoEspecial: Boolean = false
)

data class UsuarioErrores(
    val nombre: String? = null, val correo: String? = null, val clave: String? = null,
    val direccion: String? = null, val aceptaTerminos: String? = null, val fotoUri: String? = null
) {
    val hayErrores get() = listOf(nombre, correo, clave, direccion, aceptaTerminos, fotoUri).any { it != null }
}

// Separado de Android para probar los límites del formulario sin emulador.
object ValidacionUsuario {
    fun validar(nombre: String, correo: String, clave: String, direccion: String, terminos: Boolean, foto: Boolean) = UsuarioErrores(
        nombre = if (nombre.trim().length < 3) "Ingresa al menos 3 caracteres" else null,
        correo = if (!correo.trim().matches(Regex("[^\\s@]+@[^\\s@]+\\.[^\\s@]+"))) "Ingresa un correo válido" else null,
        clave = if (clave.length < 6) "Usa al menos 6 caracteres" else null,
        direccion = if (direccion.isBlank()) "Ingresa una dirección ficticia" else null,
        aceptaTerminos = if (!terminos) "Debes aceptar los términos" else null,
        fotoUri = if (!foto) "Selecciona o captura una imagen de prueba" else null
    )
}
