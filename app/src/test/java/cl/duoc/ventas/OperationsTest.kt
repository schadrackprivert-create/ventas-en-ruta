package cl.duoc.ventas

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import java.time.LocalDate

class OperationsTest {
    private fun order(status: String, date: String = "2026-11-10") = Order(1, 1, 3, emptyList(), 100, date, "Alta", status, 1)
    @Test fun terminadosNoGeneranAlertas() {
        assertTrue(operationAlerts(Snapshot(orders = listOf(order("Entregado"), order("Cancelado"))), LocalDate.parse("2026-11-11")).isEmpty())
    }
    @Test fun pendientesAtrasadosYFallidosGeneranAlertas() {
        val data = Snapshot(orders = listOf(order("Pendiente")), deliveries = listOf(Delivery(1, 1, 1, 4, "Fallido", "Sin receptor", 2)))
        val alerts = operationAlerts(data, LocalDate.parse("2026-11-11"))
        assertEquals(2, alerts.size)
        assertEquals(setOf("Pedidos", "Entregas"), alerts.map { it.destination }.toSet())
    }
    @Test fun prioridadAltaHoyNoSeMarcaAtrasada() {
        val alerts = operationAlerts(Snapshot(orders = listOf(order("Pendiente", "2026-11-11"))), LocalDate.parse("2026-11-11"))
        assertEquals("Pedido #1 prioritario", alerts.single().title)
    }
    @Test fun cambioDeVersionGeneraNuevaAlerta() {
        val original = order("Pendiente")
        val a = operationAlerts(Snapshot(orders = listOf(original)))
        val b = operationAlerts(Snapshot(orders = listOf(original.copy(version = 2))))
        assertNotEquals(a.single().id, b.single().id)
    }
    @Test fun soloHttpsOLocalSinCredenciales() {
        assertEquals("https://example.com/api/", validateApiUrl("https://example.com/api"))
        assertEquals("http://10.0.2.2:8000/", validateApiUrl("http://10.0.2.2:8000/"))
        listOf("http://example.com", "http://10.0.2.2.evil.com", "https://user:pass@example.com", "https://example.com?token=x", "file:///tmp/a").forEach {
            assertThrows(IllegalArgumentException::class.java) { validateApiUrl(it) }
        }
    }
}
