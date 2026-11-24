package cl.duoc.ventas

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.*
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File

class NavigationTest {
    @get:Rule val compose = createComposeRule()
    @Test fun cincoBotonesNaveganYMuestranContador() {
        var selected by mutableStateOf("Inicio")
        compose.setContent { MaterialTheme { SalesBottomBar(selected, 3) { selected = it } } }
        listOf("Inicio", "Cámara", "Eventos", "Alertas", "Perfil").forEach {
            compose.onNodeWithText(it).assertIsDisplayed().performClick().assertIsSelected()
            assertEquals(it, selected)
        }
        compose.onNodeWithText("3", useUnmergedTree = true).assertExists()
    }
    @Test fun reportePdfMultipaginaSePuedeAbrir() {
        val file = File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "report-test.pdf")
        try {
            val events = (1..100).map { Audit(it, "Entrega completada", "usuario", "2026-11-11", "Observación de prueba") }
            file.outputStream().use { writeEventReport(it, events, User(1, "usuario", "Vendedor", true), false) }
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
                PdfRenderer(descriptor).use { assertTrue(it.pageCount > 1) }
            }
        } finally { file.delete() }
    }
}
