package cl.duoc.ventas.auth

object AuthValidation {
    fun email(value: String) = value.trim().matches(Regex("[^\\s@]+@[^\\s@]+\\.[^\\s@]+"))
    fun registration(name: String, email: String, password: String, accepted: Boolean): String? = when {
        name.trim().length < 3 -> "Escribe tu nombre (al menos 3 caracteres)."
        !email(email) -> "Ingresa un correo válido."
        password.length < 8 -> "Usa una contraseña de al menos 8 caracteres."
        !accepted -> "Acepta las políticas para crear la cuenta."
        else -> null
    }
}
