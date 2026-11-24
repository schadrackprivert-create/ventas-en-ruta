package cl.duoc.ventas.profile.data

class UsuarioRepository(private val dao: UsuarioDao) {
    val usuarios = dao.getUsuariosFlow()
    fun buscarPorCorreo(query: String) = dao.buscarPorCorreo(query)
    suspend fun getPorId(id: Long) = dao.getPorId(id)
    suspend fun guardar(usuario: UsuarioEntity) = dao.registrar(usuario)
    suspend fun eliminar(usuario: UsuarioEntity) = dao.eliminar(usuario)
}
