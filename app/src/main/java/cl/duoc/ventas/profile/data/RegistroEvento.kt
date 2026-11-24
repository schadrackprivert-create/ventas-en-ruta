package cl.duoc.ventas.profile.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.Date

@Entity(tableName = "registro_eventos", foreignKeys = [ForeignKey(
    entity = UsuarioEntity::class, parentColumns = ["id"], childColumns = ["usuarioId"],
    onDelete = ForeignKey.CASCADE
)], indices = [Index("usuarioId")])
data class RegistroEvento(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val usuarioId: Long,
    val accion: String = "Registro local creado",
    val fecha: Date = Date()
)
