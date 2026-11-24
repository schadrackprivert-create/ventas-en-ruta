package cl.duoc.ventas.delivery

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

class EvidencePhotos(private val context: Context) {
    private val folder = File(context.cacheDir, "delivery_evidence").apply { mkdirs() }
    fun capture(): Uri {
        // Limpiar solo borradores antiguos de este módulo; nunca tocar las fotos de perfiles.
        folder.listFiles()?.filter { System.currentTimeMillis() - it.lastModified() > 86400000 }?.forEach { it.delete() }
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File.createTempFile("capture_", ".jpg", folder))
    }
    fun discardCapture(uri: Uri) {
        if (uri.authority == "${context.packageName}.fileprovider") runCatching { context.contentResolver.delete(uri, null, null) }
    }
    fun discard(path: String?) {
        path?.let { File(it) }?.takeIf { it.canonicalFile.parentFile == folder.canonicalFile }?.delete()
    }
    suspend fun prepare(uri: Uri): String = withContext(Dispatchers.IO) {
        val source = File.createTempFile("source_", ".img", folder)
        var bitmap: Bitmap? = null
        try {
            requireNotNull(context.contentResolver.openInputStream(uri)) { "No se pudo leer la foto" }.use { input ->
                source.outputStream().use { output ->
                    val buffer = ByteArray(8192)
                    var total = 0
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        require(total <= 20 * 1024 * 1024) { "Selecciona una foto de hasta 20 MB" }
                        output.write(buffer, 0, count)
                    }
                }
            }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(source.path, bounds)
            require(bounds.outWidth > 0 && bounds.outHeight > 0 && bounds.outWidth.toLong() * bounds.outHeight <= 100_000_000) { "Imagen inválida o demasiado grande" }
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1024) sample *= 2
            bitmap = requireNotNull(BitmapFactory.decodeFile(source.path, BitmapFactory.Options().apply { inSampleSize = sample })) { "No se pudo abrir la imagen" }
            val exif = ExifInterface(source)
            val matrix = Matrix().apply {
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> setScale(-1f, 1f)
                    ExifInterface.ORIENTATION_ROTATE_180 -> setRotate(180f)
                    ExifInterface.ORIENTATION_FLIP_VERTICAL -> setScale(1f, -1f)
                    ExifInterface.ORIENTATION_TRANSPOSE -> { setRotate(90f); postScale(-1f, 1f) }
                    ExifInterface.ORIENTATION_ROTATE_90 -> setRotate(90f)
                    ExifInterface.ORIENTATION_TRANSVERSE -> { setRotate(-90f); postScale(-1f, 1f) }
                    ExifInterface.ORIENTATION_ROTATE_270 -> setRotate(-90f)
                }
            }
            var current = requireNotNull(bitmap)
            val upright = Bitmap.createBitmap(current, 0, 0, current.width, current.height, matrix, true)
            if (upright !== current) current.recycle()
            current = upright
            bitmap = current
            var bytes: ByteArray
            while (true) {
                // Re-encode strips EXIF/GPS and produces a bounded PNG for the API.
                bytes = ByteArrayOutputStream().use { out -> current.compress(Bitmap.CompressFormat.PNG, 100, out); out.toByteArray() }
                if (bytes.size <= 256 * 1024) break
                require(maxOf(current.width, current.height) > 64) { "No se pudo reducir la foto" }
                val smaller = Bitmap.createScaledBitmap(current, maxOf(1, current.width * 3 / 4), maxOf(1, current.height * 3 / 4), true)
                current.recycle(); current = smaller; bitmap = current
            }
            File.createTempFile("ready_", ".png", folder).apply { writeBytes(bytes) }.path
        } finally { bitmap?.recycle(); source.delete() }
    }
}
