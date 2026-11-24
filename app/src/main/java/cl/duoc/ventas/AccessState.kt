package cl.duoc.ventas

enum class AccessState(val title: String) {
    CHECKING("Comprobando acceso"), PENDING("Solicitud de acceso pendiente"),
    REJECTED("Solicitud rechazada"), SUSPENDED("Cuenta suspendida"),
    REVOKED("Acceso revocado"), COMPANY_DENIED("Empresa no autorizada"),
    SIGN_IN("Inicia sesión"), NETWORK("No se pudo comprobar el acceso")
}

fun accessStateFor(code: String, httpStatus: Int): AccessState = when(code) {
    "ACCESS_PENDING" -> AccessState.PENDING
    "ACCESS_REJECTED" -> AccessState.REJECTED
    "ACCESS_SUSPENDED" -> AccessState.SUSPENDED
    "ACCESS_REVOKED" -> AccessState.REVOKED
    "COMPANY_DENIED" -> AccessState.COMPANY_DENIED
    else -> if(httpStatus == 401) AccessState.SIGN_IN else AccessState.NETWORK
}
