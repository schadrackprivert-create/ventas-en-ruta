package cl.duoc.ventas

import org.junit.Test
import org.junit.Assert.assertEquals

class AccessStateTest {
    @Test fun pendingIsNotGenericLoginFailure() { assertEquals(AccessState.PENDING,accessStateFor("ACCESS_PENDING",403)) }
    @Test fun rejectedIsNotPending() { assertEquals(AccessState.REJECTED,accessStateFor("ACCESS_REJECTED",403)) }
    @Test fun suspensionKeepsItsExplanation() { assertEquals(AccessState.SUSPENDED,accessStateFor("ACCESS_SUSPENDED",401)) }
    @Test fun revokedAndForeignMembershipAreDenied() {
        assertEquals(AccessState.REVOKED,accessStateFor("ACCESS_REVOKED",403))
        assertEquals(AccessState.COMPANY_DENIED,accessStateFor("COMPANY_DENIED",403))
    }
    @Test fun expiredSessionAndConnectionAreDifferent() {
        assertEquals(AccessState.SIGN_IN,accessStateFor("REQUEST_ERROR",401))
        assertEquals(AccessState.NETWORK,accessStateFor("",503))
    }
}
