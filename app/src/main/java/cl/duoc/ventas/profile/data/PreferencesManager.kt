package cl.duoc.ventas.profile.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.profilePreferences by preferencesDataStore("perfil_preferencias")

class PreferencesManager(private val store: DataStore<Preferences>) {
    constructor(context: Context) : this(context.applicationContext.profilePreferences)
    private val modeKey = booleanPreferencesKey("modoEspecial")
    val modoEspecialFlow: Flow<Boolean> = store.data.map { it[modeKey] ?: false }
    suspend fun guardarModoEspecial(value: Boolean) { store.edit { it[modeKey] = value } }
}
