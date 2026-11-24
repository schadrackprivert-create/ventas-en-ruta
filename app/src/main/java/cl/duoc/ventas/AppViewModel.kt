package cl.duoc.ventas

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException
import org.json.JSONObject
import java.io.IOException
import java.io.File
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.cancelChildren

data class UiState(val user: User? = null, val data: Snapshot = Snapshot(), val busy: Boolean = false, val offline: Boolean = false, val message: String = "", val accessState: AccessState = AccessState.CHECKING)

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private var linkedUid: String? = null
    private val firebase = com.google.firebase.FirebaseApp.getApps(application).firstOrNull()?.let { com.google.firebase.auth.FirebaseAuth.getInstance(it) }
    private val accountListener = com.google.firebase.auth.FirebaseAuth.AuthStateListener { auth ->
        if (linkedUid != null && linkedUid != auth.currentUser?.uid) {
            linkedUid = null
            viewModelScope.coroutineContext.cancelChildren()
            viewModelScope.launch { repo.clearSession(); photo.value = null; mutable.value = UiState() }
        }
    }
    private val repo = Repository(application)
    private val mutable = MutableStateFlow(UiState())
    val state = mutable.asStateFlow()
    private val photo = MutableStateFlow<ByteArray?>(null)
    val evidence = photo.asStateFlow()
    init { firebase?.addAuthStateListener(accountListener) }
    override fun onCleared() { firebase?.removeAuthStateListener(accountListener); super.onCleared() }
    fun loginFirebase(url: String) {
        if (mutable.value.busy) return
        mutable.value = UiState(busy = true)
        linkedUid = firebase?.currentUser?.uid
        viewModelScope.launch {
            try {
                val login = repo.loginFirebase(url)
                mutable.update { it.copy(user = login.user, data = repo.refresh(), offline = false) }
            } catch (e: Exception) { failed(e) }
            finally { mutable.update { it.copy(busy = false) } }
        }
    }
    fun closeEvidence() { photo.value = null }
    fun loadEvidence(id: Int) {
        if (mutable.value.busy || mutable.value.offline) return
        mutable.update { it.copy(busy = true, message = "") }
        viewModelScope.launch {
            try {
                val response = repo.api!!.evidence(repo.auth, id)
                photo.value = withContext(Dispatchers.Default) { Base64.decode(response.image_base64, Base64.DEFAULT) }
            } catch (e: Exception) { failed(e) }
            finally { mutable.update { it.copy(busy = false) } }
        }
    }
    fun attachEvidence(delivery: Delivery, path: String, done: () -> Unit) {
        if (mutable.value.busy || mutable.value.offline) return
        mutable.update { it.copy(busy = true, message = "") }
        viewModelScope.launch {
            try {
                val encoded = withContext(Dispatchers.IO) {
                    val file = File(path)
                    require(file.length() in 1..262144) { "Foto inválida o demasiado grande" }
                    Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)
                }
                repo.api!!.attachEvidence(repo.auth, delivery.id, mapOf("version" to delivery.version, "image_base64" to encoded))
                done()
                mutable.update { it.copy(message = "Foto guardada en la entrega") }
                mutable.update { it.copy(data = repo.refresh(), offline = false) }
            } catch (e: Exception) { failed(e) }
            finally { mutable.update { it.copy(busy = false) } }
        }
    }
    private fun error(e: Exception): String = if (e is HttpException) {
        runCatching { JSONObject(e.response()?.errorBody()?.string().orEmpty()).getString("error") }.getOrDefault("Error HTTP ${e.code()}")
    } else if (e is IOException) "No se pudo conectar. Revisa la API y vuelve a actualizar." else e.message ?: "No se pudo completar la operación"

    private suspend fun failed(e: Exception) {
        if (e is CancellationException) throw e
        val payload = if(e is HttpException) runCatching { JSONObject(e.response()?.errorBody()?.string().orEmpty()) }.getOrNull() else null
        val code=payload?.optString("code").orEmpty()
        val message=payload?.optString("error")?.takeIf { it.isNotBlank() } ?: if(e is IOException) "No hay conexión. Comprueba Internet y vuelve a intentar." else e.message.orEmpty()
        if (e is HttpException && (e.code() == 401 || code.startsWith("ACCESS_") || code == "COMPANY_DENIED")) {
            repo.clearSession()
            photo.value = null
            mutable.value = UiState(message = message, accessState=accessStateFor(code,e.code()))
        } else mutable.update { it.copy(message = message, offline = it.offline || e is IOException, accessState=AccessState.NETWORK) }
    }
    fun login(url: String, username: String, password: String) {
        if (mutable.value.busy) return
        linkedUid = null
        viewModelScope.launch {
            mutable.update { it.copy(busy = true, message = "") }
            try {
                repo.connect(url)
                val login = repo.login(username, password)
                mutable.update { it.copy(user = login.user, data = Snapshot(), offline = false) }
                mutable.update { it.copy(data = repo.refresh()) }
            } catch (e: Exception) { failed(e) }
            finally { mutable.update { it.copy(busy = false) } }
        }
    }
    fun refresh(silent: Boolean = false) {
        if (mutable.value.busy || mutable.value.user == null) return
        viewModelScope.launch {
            mutable.update { it.copy(busy = true, message = if(silent) it.message else "") }
            try { val data = repo.refresh(); mutable.update { it.copy(user=data.current_user?:it.user, data = data, offline = false, message = if(silent) it.message else "Información actualizada") } }
            catch (e: Exception) {
                if (e is IOException) repo.cached()?.let { data -> mutable.update { it.copy(data = data) } }
                failed(e)
            } finally { mutable.update { it.copy(busy = false) } }
        }
    }
    fun write(resource: String, id: Int? = null, body: Map<String, Any>, done: () -> Unit = {}) {
        if (mutable.value.busy || mutable.value.offline) return
        viewModelScope.launch {
            mutable.update { it.copy(busy = true, message = "") }
            try {
                if (id == null) repo.api!!.create(repo.auth, resource, body) else repo.api!!.update(repo.auth, resource, id, body)
                done()
                mutable.update { it.copy(message = "Cambio guardado") }
                val data = repo.refresh()
                mutable.update { it.copy(data = data, offline = false) }
            } catch (e: Exception) { failed(e) }
            finally { mutable.update { it.copy(busy = false) } }
        }
    }
    fun logout(done: () -> Unit = {}) {
        if (mutable.value.busy) return
        viewModelScope.launch {
            mutable.update { it.copy(busy = true) }
            try { repo.api?.logout(repo.auth) } catch (_: IOException) {} catch (_: HttpException) {}
            finally { val wasFirebase = linkedUid != null; linkedUid = null; repo.clearSession(); photo.value = null; mutable.value = UiState(accessState=AccessState.SIGN_IN); if (wasFirebase) firebase?.signOut(); done() }
        }
    }
}
