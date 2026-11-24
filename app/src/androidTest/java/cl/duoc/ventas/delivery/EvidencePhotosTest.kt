package cl.duoc.ventas.delivery

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class EvidencePhotosTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    @Test fun rotatesShrinksAndRemovesLocation() = runBlocking {
        val source = File.createTempFile("test-evidence", ".jpg", context.cacheDir)
        val photo = Bitmap.createBitmap(2000, 1000, Bitmap.Config.ARGB_8888)
        photo.eraseColor(android.graphics.Color.BLUE)
        source.outputStream().use { photo.compress(Bitmap.CompressFormat.JPEG, 90, it) }; photo.recycle()
        ExifInterface(source).apply {
            setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_ROTATE_90.toString())
            setLatLong(-33.0, -70.0); saveAttributes()
        }
        val photos = EvidencePhotos(context)
        var result: String? = null
        try {
            result = photos.prepare(Uri.fromFile(source))
            val file = File(result)
            assertTrue(file.length() in 1..262144)
            val bitmap = BitmapFactory.decodeFile(result)
            assertTrue(bitmap.height > bitmap.width)
            assertTrue(maxOf(bitmap.width, bitmap.height) <= 1024)
            bitmap.recycle()
            assertNull(ExifInterface(file).latLong)
            assertTrue(file.readBytes().take(8).toByteArray().contentEquals(byteArrayOf(-119, 80, 78, 71, 13, 10, 26, 10)))
        } finally { source.delete(); photos.discard(result) }
    }
    @Test fun rejectsNonImageAndRemovesIntermediateCopy() = runBlocking {
        val source = File.createTempFile("test-invalid", ".txt", context.cacheDir)
        source.writeText("No es una foto")
        val folder = File(context.cacheDir, "delivery_evidence")
        val before = folder.list()?.toSet().orEmpty()
        try {
            try { EvidencePhotos(context).prepare(Uri.fromFile(source)); fail("Aceptó contenido inválido") }
            catch (_: IllegalArgumentException) { }
            assertEquals(before, folder.list()?.toSet().orEmpty())
        } finally { source.delete() }
    }
}
