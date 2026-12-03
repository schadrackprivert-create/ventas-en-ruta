package cl.duoc.ventas.auth

import android.app.Activity
import android.app.Application
import androidx.credentials.*
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

data class AccountState(
    val configured: Boolean = false, val googleConfigured: Boolean = false,
    val busy: Boolean = false, val uid: String? = null, val email: String = "",
    val name: String = "", val verified: Boolean = false, val checked: Boolean = false,
    val error: String = "", val message: String = ""
)

class AuthViewModel(application: Application) : AndroidViewModel(application) {
    private val auth = FirebaseApp.getApps(application).firstOrNull()?.let(FirebaseAuth::getInstance)
    private val webClientId: String = application.resources.getIdentifier("default_web_client_id", "string", application.packageName)
        .takeIf { it != 0 }?.let(application::getString).orEmpty()
    private val mutable = MutableStateFlow(AccountState(configured = auth != null, googleConfigured = webClientId.isNotBlank()))
    val state = mutable.asStateFlow()
    private val listener = FirebaseAuth.AuthStateListener { sync() }

    init {
        auth?.setLanguageCode("es")
        auth?.addAuthStateListener(listener)
        sync()
        val pending = auth?.pendingAuthResult
        if (pending != null) work { pending.await(); refreshUser() }
        else if (auth?.currentUser != null) checkVerification()
    }
    private fun sync() {
        val user = auth?.currentUser
        mutable.update { it.copy(uid = user?.uid, email = user?.email.orEmpty(), name = user?.displayName.orEmpty(),
            verified = user?.isEmailVerified == true, checked = if (it.uid == user?.uid) it.checked else false) }
    }
    private suspend fun refreshUser() {
        val user = checkNotNull(auth?.currentUser) { "Inicia sesión para continuar." }
        user.reload().await()
        user.getIdToken(true).await()
        sync()
        mutable.update { it.copy(checked = true) }
    }
    private fun work(block: suspend () -> Unit) {
        if (mutable.value.busy) return
        if (auth == null) { mutable.update { it.copy(error = "El registro aún no está disponible: falta conectar el proyecto Firebase.") }; return }
        mutable.update { it.copy(busy = true, error = "", message = "") }
        viewModelScope.launch {
            try { block() }
            catch (e: Exception) {
                if (e is CancellationException) throw e
                mutable.update { it.copy(error = when (e) {
                    is GetCredentialCancellationException -> "Acceso cancelado. Puedes intentarlo de nuevo."
                    is NoCredentialException -> "No hay una cuenta Google disponible. Añade una cuenta al dispositivo."
                    is FirebaseNetworkException -> "No se pudo conectar. Revisa Internet e inténtalo otra vez."
                    is FirebaseTooManyRequestsException -> "Demasiados intentos. Espera unos minutos."
                    is FirebaseAuthWeakPasswordException -> "La contraseña no cumple la política del proyecto. Usa una más segura."
                    is FirebaseAuthUserCollisionException -> "No se pudo crear la cuenta. Prueba iniciar sesión o recuperar tu contraseña."
                    is FirebaseAuthInvalidCredentialsException -> "Revisa el correo, la contraseña y la configuración del proveedor."
                    is FirebaseAuthException -> when (e.errorCode) {
                        "ERROR_WEB_CONTEXT_CANCELED" -> "Acceso cancelado."
                        "ERROR_OPERATION_NOT_ALLOWED" -> "Este proveedor todavía no está habilitado en Firebase."
                        else -> "No se pudo autenticar la cuenta. Revisa tus datos o recupera tu contraseña."
                    }
                    is IllegalArgumentException, is IllegalStateException -> e.message ?: "Revisa los datos."
                    else -> "No se pudo completar el acceso. Revisa la configuración e inténtalo de nuevo."
                }) }
            } finally { sync(); mutable.update { it.copy(busy = false) } }
        }
    }
    fun register(email: String, password: String, confirmation: String, accepted: Boolean) = work {
        require(AuthValidation.registration(email, password, confirmation, accepted) == null) {
            AuthValidation.registration(email, password, confirmation, accepted).orEmpty()
        }
        val user = checkNotNull(auth!!.createUserWithEmailAndPassword(email.trim(), password).await().user)
        // Una cuenta creada puede quedar pendiente si el envío de correo falla; se ofrece reenviar.
        // El nombre se completa posteriormente en Perfil; no se inventa una identidad.
        user.sendEmailVerification().await()
        sync()
        mutable.update { it.copy(message = "Cuenta creada. Revisa tu correo y abre el enlace de verificación.") }
    }
    fun login(email: String, password: String) = work {
        require(AuthValidation.email(email) && password.isNotEmpty()) { "Ingresa tu correo y contraseña." }
        auth!!.signInWithEmailAndPassword(email.trim(), password).await()
        refreshUser()
    }
    fun resend() = work {
        checkNotNull(auth!!.currentUser).sendEmailVerification().await()
        mutable.update { it.copy(message = "Correo de verificación enviado. Revisa también spam.") }
    }
    fun checkVerification() = work {
        refreshUser()
        mutable.update { it.copy(message = if (it.verified) "Correo verificado." else "El correo sigue pendiente. Abre el enlace recibido y vuelve a comprobar.") }
    }
    fun reset(email: String) = work {
        require(AuthValidation.email(email)) { "Ingresa un correo válido para recuperar tu contraseña." }
        auth!!.sendPasswordResetEmail(email.trim()).await()
        mutable.update { it.copy(message = "Si existe una cuenta compatible, recibirás instrucciones en ese correo.") }
    }
    fun google(activity: Activity, accepted: Boolean) = work {
        require(accepted) { "Acepta las políticas antes de continuar." }
        require(webClientId.isNotBlank()) { "Falta configurar el cliente web de Google en Firebase." }
        val option = GetSignInWithGoogleOption.Builder(webClientId).build()
        val result = CredentialManager.create(activity).getCredential(activity, GetCredentialRequest.Builder().addCredentialOption(option).build())
        val credential = result.credential
        require(credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) { "Google no devolvió una credencial compatible." }
        val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
        auth!!.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
        refreshUser()
    }
    fun apple(activity: Activity, accepted: Boolean) = work {
        require(accepted) { "Acepta las políticas antes de continuar." }
        val provider = OAuthProvider.newBuilder("apple.com").setScopes(listOf("email", "name"))
        (auth!!.pendingAuthResult ?: auth.startActivityForSignInWithProvider(activity, provider.build())).await()
        refreshUser()
    }
    fun logout() = work {
        auth!!.signOut()
        mutable.update { it.copy(checked = false) }
        CredentialManager.create(getApplication<Application>()).clearCredentialState(ClearCredentialStateRequest())
    }
    override fun onCleared() { auth?.removeAuthStateListener(listener); super.onCleared() }
}
