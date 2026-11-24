package cl.duoc.ventas

import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import java.io.OutputStream
import java.time.LocalDate

data class OperationAlert(val id: String, val title: String, val detail: String, val destination: String)

fun operationAlerts(data: Snapshot, today: LocalDate = LocalDate.now()): List<OperationAlert> = buildList {
    data.access_requests.orEmpty().filter { it.status == "pending" }.distinctBy { it.uid }.forEach {
        add(OperationAlert("access-${it.uid}", "Nueva solicitud de acceso", "${it.name.ifBlank { it.email }} · ${it.email}", "Solicitudes"))
    }
    data.deliveries.filter { it.status == "Fallido" }.forEach {
        add(OperationAlert("delivery-${it.id}-${it.version}", "Entrega #${it.id} fallida", it.note.ifBlank { "Revisa la entrega y coordina un nuevo intento." }, "Entregas"))
    }
    data.orders.filter { it.status !in listOf("Entregado", "Cancelado") }.forEach {
        val overdue = runCatching { LocalDate.parse(it.date).isBefore(today) }.getOrDefault(false)
        if (overdue) add(OperationAlert("order-${it.id}-${it.version}", "Pedido #${it.id} atrasado", "Fecha prevista: ${it.date} · ${it.status}", "Pedidos"))
        else if (it.status == "Pendiente" && it.priority == "Alta") add(OperationAlert("order-${it.id}-${it.version}", "Pedido #${it.id} prioritario", "Pendiente de confirmación", "Pedidos"))
    }
}

fun validateApiUrl(value: String): String {
    val uri = java.net.URI(value.trim())
    require(uri.scheme in listOf("http", "https") && !uri.host.isNullOrBlank() && uri.userInfo == null && uri.fragment == null && uri.query == null) { "Ingresa una URL de API válida, sin credenciales ni parámetros" }
    require(uri.scheme == "https" || uri.host in listOf("10.0.2.2", "127.0.0.1", "localhost")) { "Usa HTTPS. HTTP solo está permitido para la demostración local." }
    return value.trim().trimEnd('/') + "/"
}

/** Exporta únicamente eventos ya filtrados por el servidor para el usuario actual. */
fun writeEventReport(output: OutputStream, events: List<Audit>, user: User, offline: Boolean) {
    val pdf = PdfDocument()
    try {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 11f }
        var page: PdfDocument.Page? = null
        var y = 50f
        var pageNumber = 0
        fun newPage() {
            page?.let(pdf::finishPage)
            page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, ++pageNumber).create())
            y = 50f
        }
        fun line(text: String) {
            // Ajuste por ancho real, también para palabras largas.
            var remaining = text.replace('\n', ' ').replace('\r', ' ')
            do {
                if (page == null || y > 790) newPage()
                val count = paint.breakText(remaining, true, 505f, null).coerceAtLeast(1).coerceAtMost(remaining.length)
                page!!.canvas.drawText(remaining.take(count), 45f, y, paint)
                remaining = remaining.drop(count); y += 17
            } while (remaining.isNotEmpty())
        }
        line("Ventas en Ruta - Reporte de eventos")
        line("${user.username} - ${user.role} - ${LocalDate.now()}")
        line(if (offline) "Datos guardados sin conexion" else "Datos de la ultima sincronizacion")
        line("Reporte de operaciones. ${events.size} eventos seleccionados.")
        if (events.isEmpty()) line("Sin eventos para el filtro seleccionado.")
        events.forEach { line("Pedido #${it.order_id} - ${it.date}"); line("${it.event} - ${it.actor}"); if (!it.note.isNullOrBlank()) line(it.note); line(" ") }
        page?.let(pdf::finishPage)
        pdf.writeTo(output)
    } finally { pdf.close() }
}
