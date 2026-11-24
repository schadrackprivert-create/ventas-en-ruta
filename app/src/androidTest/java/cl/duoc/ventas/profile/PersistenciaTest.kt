package cl.duoc.ventas.profile

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import cl.duoc.ventas.profile.data.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.Date
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class PersistenciaTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    @Test fun roomPersisteFiltraYBorraConCascada() = runBlocking {
        val name = "test-${UUID.randomUUID()}.db"
        var db = Room.databaseBuilder(context, AppDatabase::class.java, name).build()
        try {
            val date = Date(1700000000000)
            val id = db.usuarioDao().registrar(UsuarioEntity(nombre = "Ana Demo", correo = "ana@example.test", direccion = "Calle Demo", modoEspecial = true, fotoPath = "file:///demo.jpg", fechaRegistro = date))
            assertEquals(1, db.usuarioDao().contarEventos(id))
            db.close()
            db = Room.databaseBuilder(context, AppDatabase::class.java, name).build()
            val restored = requireNotNull(db.usuarioDao().getPorId(id))
            assertEquals(date, restored.fechaRegistro)
            assertTrue(restored.modoEspecial)
            assertEquals(1, db.usuarioDao().buscarPorCorreo("ANA@").first().size)
            assertTrue(db.usuarioDao().buscarPorCorreo("ausente").first().isEmpty())
            assertEquals(1, db.usuarioDao().getUsuariosFlow().first().size)
            db.usuarioDao().eliminar(restored)
            assertEquals(0, db.usuarioDao().contarEventos(id))
            assertTrue(db.usuarioDao().getUsuariosFlow().first().isEmpty())
        } finally { db.close(); context.deleteDatabase(name) }
    }
    @Test fun dataStorePersisteTrasRecrearInstancia() = runBlocking {
        val file = File(context.cacheDir, "${UUID.randomUUID()}.preferences_pb")
        var job = SupervisorJob()
        try {
            var manager = PreferencesManager(PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job), produceFile = { file }))
            assertFalse(manager.modoEspecialFlow.first())
            manager.guardarModoEspecial(true)
            job.cancelAndJoin()
            job = SupervisorJob()
            manager = PreferencesManager(PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job), produceFile = { file }))
            assertTrue(manager.modoEspecialFlow.first())
        } finally { job.cancelAndJoin(); file.delete() }
    }
    @Test fun fotoImportadaSobreviveAlBorradoDelOriginal() = runBlocking {
        val original = File(context.cacheDir, "${UUID.randomUUID()}.png")
        val bitmap = Bitmap.createBitmap(16,16,Bitmap.Config.ARGB_8888)
        original.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }; bitmap.recycle()
        val photos = PhotoStore(context)
        val imported = photos.importar(Uri.fromFile(original))
        try { original.delete(); assertTrue(photos.existe(imported)) }
        finally { imported.path?.let { File(it).delete() }; original.delete() }
    }
    @Test fun archivoNoImagenSeRechaza() = runBlocking {
        val file = File(context.cacheDir, "${UUID.randomUUID()}.txt").apply { writeText("no es imagen") }
        try {
            var rejected = false
            try { PhotoStore(context).importar(Uri.fromFile(file)) } catch (_: IllegalArgumentException) { rejected = true }
            assertTrue(rejected)
        } finally { file.delete() }
    }
    @Test fun capturaCanceladaSePuedeDescartar() = runBlocking {
        val photos = PhotoStore(context)
        val uri = photos.crearCaptura()
        assertEquals("cl.duoc.ventas.fileprovider", uri.authority)
        photos.descartarCaptura(uri)
        var exists = true
        try { context.contentResolver.openInputStream(uri)?.close() } catch (_: java.io.FileNotFoundException) { exists = false }
        assertFalse(exists)
    }
}
