package cl.duoc.ventas.profile.data

import android.net.Uri
import androidx.room.TypeConverter
import java.util.Date

class Converters {
    // Room guarda fechas como milisegundos UTC; no se pierde información de zona al convertir.
    @TypeConverter fun fromDate(value: Date?): Long? = value?.time
    @TypeConverter fun toDate(value: Long?): Date? = value?.let(::Date)
    // Las URI importadas apuntan a copias privadas, nunca a permisos temporales de galería.
    @TypeConverter fun fromUri(value: Uri?): String? = value?.toString()
    @TypeConverter fun toUri(value: String?): Uri? = value?.let(Uri::parse)
}
