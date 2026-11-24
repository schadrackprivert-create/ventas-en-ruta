package cl.duoc.ventas.profile.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface UsuarioDao {
    @Query("SELECT * FROM usuarios ORDER BY id DESC") fun getUsuariosFlow(): Flow<List<UsuarioEntity>>
    @Query("SELECT * FROM usuarios WHERE id = :id") suspend fun getPorId(id: Long): UsuarioEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertar(usuario: UsuarioEntity): Long
    @Delete suspend fun eliminar(usuario: UsuarioEntity)
    @Query("SELECT * FROM usuarios WHERE instr(lower(correo), lower(:query)) > 0 ORDER BY id DESC")
    fun buscarPorCorreo(query: String): Flow<List<UsuarioEntity>>
    @Insert suspend fun insertarEvento(evento: RegistroEvento)
    @Query("SELECT COUNT(*) FROM registro_eventos WHERE usuarioId = :id") suspend fun contarEventos(id: Long): Int
    @Transaction suspend fun registrar(usuario: UsuarioEntity): Long {
        val id = insertar(usuario)
        insertarEvento(RegistroEvento(usuarioId = id))
        return id
    }
}
