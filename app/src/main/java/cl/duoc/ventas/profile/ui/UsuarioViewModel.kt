package cl.duoc.ventas.profile.ui

import android.net.Uri
import androidx.lifecycle.*
import androidx.lifecycle.viewmodel.CreationExtras
import cl.duoc.ventas.profile.data.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

class UsuarioViewModel(
    private val repo: UsuarioRepository,
    private val preferences: PreferencesManager,
    private val photos: PhotoStore,
    private val saved: SavedStateHandle
) : ViewModel() {
    private val _uiState = MutableStateFlow(UsuarioUiState(
        nombre = saved["nombre"] ?: "", correo = saved["correo"] ?: "", direccion = saved["direccion"] ?: "",
        aceptaTerminos = saved["terminos"] ?: false, fotoUri = saved.get<String>("foto")?.let(Uri::parse)
    ))
    val uiState = _uiState.asStateFlow()
    private val _errores = MutableStateFlow(UsuarioErrores())
    val errores = _errores.asStateFlow()
    private val _cargando = MutableStateFlow(true)
    val cargando = _cargando.asStateFlow()
    private val _ocupado = MutableStateFlow(false)
    val ocupado = _ocupado.asStateFlow()
    private val _mensajeExito = MutableStateFlow("")
    val mensajeExito = _mensajeExito.asStateFlow()
    private val _error = MutableStateFlow("")
    val error = _error.asStateFlow()
    private val _registro = MutableStateFlow<UsuarioEntity?>(null)
    val registro = _registro.asStateFlow()
    private val _busqueda = MutableStateFlow("")
    val busqueda = _busqueda.asStateFlow()
    @OptIn(ExperimentalCoroutinesApi::class)
    val usuarios = _busqueda.flatMapLatest { if (it.isBlank()) repo.usuarios else repo.buscarPorCorreo(it) }
        .catch { _error.value = "No se pudo leer el listado local" }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    private var validarEnCambios = false
    private var feedback: Job? = null

    private var inicializado = false
    fun cargarInicial() {
        if (inicializado) return
        inicializado = true
        viewModelScope.launch {
            try {
                delay(1500)
                _uiState.update { it.copy(modoEspecial = preferences.modoEspecialFlow.first()) }
                saved.get<Long>("registroId")?.let { _registro.value = repo.getPorId(it) }
            } catch (e: Exception) { reportar(e) }
            finally { _cargando.value = false }
        }
    }
    private fun reportar(e: Exception) {
        if (e is CancellationException) throw e
        _error.value = e.message ?: "No se pudo completar la operación local"
    }
    fun mostrarError(message: String) { _error.value = message }
    private fun cambiar(transform: (UsuarioUiState) -> UsuarioUiState) {
        _uiState.update(transform)
        val s = _uiState.value
        saved["nombre"] = s.nombre; saved["correo"] = s.correo; saved["direccion"] = s.direccion
        saved["terminos"] = s.aceptaTerminos; saved["foto"] = s.fotoUri?.toString()
        // La clave es un ejercicio de validación: nunca se persiste en Room ni SavedStateHandle.
        if (validarEnCambios) validarFormulario()
    }
    fun onNombreChange(value: String) = cambiar { it.copy(nombre = value) }
    fun onCorreoChange(value: String) = cambiar { it.copy(correo = value) }
    fun onClaveChange(value: String) = cambiar { it.copy(clave = value) }
    fun onDireccionChange(value: String) = cambiar { it.copy(direccion = value) }
    fun onTerminosChange(value: Boolean) = cambiar { it.copy(aceptaTerminos = value) }
    fun buscar(value: String) { _busqueda.value = value }
    fun crearCaptura(): Uri = photos.crearCaptura()
    fun descartarCaptura(uri: Uri) { viewModelScope.launch { photos.descartarCaptura(uri) } }
    fun actualizarFoto(uri: Uri?, captura: Boolean = false) {
        if (uri == null || _ocupado.value) return
        _ocupado.value = true
        viewModelScope.launch {
            try { val imported = photos.importar(uri); cambiar { it.copy(fotoUri = imported) }; _error.value = "" }
            catch (e: Exception) { reportar(e) }
            finally { if (captura) photos.descartarCaptura(uri); _ocupado.value = false }
        }
    }
    fun toggleModoEspecial() {
        if (_ocupado.value || _cargando.value) return
        _ocupado.value = true
        viewModelScope.launch {
            try {
                val next = !_uiState.value.modoEspecial
                preferences.guardarModoEspecial(next)
                cambiar { it.copy(modoEspecial = next) }
                _error.value = ""
                feedback?.cancel()
                feedback = viewModelScope.launch {
                    _mensajeExito.value = "Preferencia guardada en el dispositivo"
                    delay(2000)
                    _mensajeExito.value = ""
                }
            } catch (e: Exception) { reportar(e) }
            finally { _ocupado.value = false }
        }
    }
    fun validarFormulario(): Boolean {
        validarEnCambios = true
        val s = _uiState.value
        _errores.value = ValidacionUsuario.validar(s.nombre, s.correo, s.clave, s.direccion,
            s.aceptaTerminos, s.fotoUri?.let(photos::existe) == true)
        return !_errores.value.hayErrores
    }
    fun guardarEnRoom(onSaved: () -> Unit) {
        if (_ocupado.value || _cargando.value || !validarFormulario()) return
        _ocupado.value = true
        val s = _uiState.value
        viewModelScope.launch {
            try {
                val entity = UsuarioEntity(nombre = s.nombre.trim(), correo = s.correo.trim(), direccion = s.direccion.trim(),
                    modoEspecial = s.modoEspecial, fotoPath = s.fotoUri.toString())
                val id = repo.guardar(entity)
                _registro.value = entity.copy(id = id)
                saved["registroId"] = id
                _error.value = ""
                validarEnCambios = false
                cambiar { it.copy(clave = "") }
                onSaved()
            } catch (e: Exception) { reportar(e) }
            finally { _ocupado.value = false }
        }
    }
    fun verRegistro(usuario: UsuarioEntity) { _registro.value = usuario; saved["registroId"] = usuario.id }
    fun eliminar(usuario: UsuarioEntity) {
        if (_ocupado.value) return
        _ocupado.value = true
        viewModelScope.launch {
            try {
                repo.eliminar(usuario)
                if (_registro.value?.id == usuario.id) { _registro.value = null; saved.remove<Long>("registroId") }
            } catch (e: Exception) { reportar(e) }
            finally { _ocupado.value = false }
        }
    }
}

class UsuarioViewModelFactory(private val repo: UsuarioRepository, private val preferences: PreferencesManager, private val photos: PhotoStore) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
        require(modelClass.isAssignableFrom(UsuarioViewModel::class.java))
        @Suppress("UNCHECKED_CAST")
        return UsuarioViewModel(repo, preferences, photos, extras.createSavedStateHandle()) as T
    }
}
