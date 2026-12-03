package cl.duoc.ventas.auth

object AuthValidation {
    fun email(value: String) = value.trim().matches(Regex("[^\\s@]+@[^\\s@]+\\.[^\\s@]+"))
    fun registration(email: String, password: String, confirmation: String, accepted: Boolean): String? = when {
        !email(email) -> "Ingresa un correo válido."
        password.length < 8 -> "Usa una contraseña de al menos 8 caracteres."
        password != confirmation -> "Las contraseñas no coinciden."
        !accepted -> "Acepta las políticas para crear la cuenta."
        else -> null
    }
}
