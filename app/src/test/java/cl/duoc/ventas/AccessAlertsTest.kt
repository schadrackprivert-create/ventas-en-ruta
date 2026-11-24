package cl.duoc.ventas

import org.junit.Test
import org.junit.Assert.*

class AccessAlertsTest {
    private val request=AccessRequest("test-uid","person@example.test","Persona","2026-11-19T00:00:00Z", "pending")
    @Test fun pendingRequestAppearsInBellAndOnlyOnce() {
        val alerts=operationAlerts(Snapshot(access_requests=listOf(request,request)))
        assertEquals(1,alerts.size)
        assertEquals("Solicitudes",alerts.single().destination)
        assertTrue(alerts.single().detail.contains("Persona"))
    }
    @Test fun resolvedRequestsLeaveBell() {
        for(status in listOf("approved","rejected","suspended")) {
            assertTrue(operationAlerts(Snapshot(access_requests=listOf(request.copy(status=status)))).isEmpty())
        }
    }
    @Test fun oldApiWithoutRequestsRemainsCompatible() {
        assertTrue(operationAlerts(Snapshot(access_requests=null)).isEmpty())
    }
}
