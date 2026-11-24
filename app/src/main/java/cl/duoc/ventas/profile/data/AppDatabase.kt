package cl.duoc.ventas.profile.data

import android.content.Context
import androidx.room.*

@Database(entities = [UsuarioEntity::class, RegistroEvento::class], version = 1, exportSchema = true)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun usuarioDao(): UsuarioDao
    companion object {
        @Volatile private var instance: AppDatabase? = null
        fun getDatabase(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "perfiles.db")
                // Primera versión del esquema: no existe una migración anterior. Para v2 añadir
                // Migration(1, 2) y una prueba de migración; nunca borrar datos como alternativa.
                .build().also { instance = it }
        }
    }
}
