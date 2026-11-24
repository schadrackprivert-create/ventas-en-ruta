package cl.duoc.ventas.profile.data

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Environment
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class PhotoStore(private val context: Context) {
    fun crearCaptura(): Uri {
        val parent = requireNotNull(context.getExternalFilesDir(Environment.DIRECTORY_PICTURES)) { "Almacenamiento no disponible" }
        val folder = File(parent, "capturas").apply { mkdirs() }
        val file = File.createTempFile("captura_", ".jpg", folder)
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }
    suspend fun importar(uri: Uri): Uri = withContext(Dispatchers.IO) {
        val folder = File(context.filesDir, "fotos").apply { mkdirs() }
        val file = File.createTempFile("perfil_", ".img", folder)
        try {
            requireNotNull(context.contentResolver.openInputStream(uri)) { "No se pudo abrir la imagen" }.use { input ->
                file.outputStream().use { output ->
                    val buffer = ByteArray(8192)
                    var total = 0
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        total += n
                        require(total <= 20 * 1024 * 1024) { "La imagen supera 20 MB" }
                        output.write(buffer, 0, n)
                    }
                }
            }
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.path, options)
            require(options.outWidth > 0 && options.outHeight > 0) { "El archivo no es una imagen válida" }
            Uri.fromFile(file)
        } catch (e: Exception) { file.delete(); throw e }
    }
    suspend fun descartarCaptura(uri: Uri) = withContext(Dispatchers.IO) {
        if (uri.authority == "${context.packageName}.fileprovider") {
            runCatching { context.contentResolver.delete(uri, null, null) }
        }
        Unit
    }
    fun existe(uri: Uri): Boolean = uri.scheme == "file" && uri.path?.let { File(it).isFile } == true
}
