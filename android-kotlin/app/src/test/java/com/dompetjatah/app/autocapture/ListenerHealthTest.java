package com.dompetjatah.app.autocapture;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.dompetjatah.app.autocapture.ListenerHealth.Status;

import org.junit.Test;

public class ListenerHealthTest {

    @Test
    public void grantedAccessAloneIsNotAConnection() {
        assertEquals(Status.DISCONNECTED, ListenerHealth.status(true, false));
        assertEquals(Status.CONNECTED, ListenerHealth.status(true, true));
        assertEquals(Status.NO_PERMISSION, ListenerHealth.status(false, false));
        // Revoking access can be seen before the disconnect callback arrives.
        assertEquals(Status.NO_PERMISSION, ListenerHealth.status(false, true));
    }

    @Test
    public void rebindsOnlyWhenGrantedAndDisconnected() {
        assertTrue(ListenerHealth.shouldRebind(Status.DISCONNECTED, 5, ListenerHealth.NEVER));
        assertFalse(ListenerHealth.shouldRebind(Status.CONNECTED, 5, ListenerHealth.NEVER));
        assertFalse(ListenerHealth.shouldRebind(Status.NO_PERMISSION, 5, ListenerHealth.NEVER));
    }

    @Test
    public void rebindRequestsKeepAGap() {
        long first = 1000;
        long gap = ListenerHealth.MIN_REBIND_GAP_MS;
        assertFalse(ListenerHealth.shouldRebind(Status.DISCONNECTED, first + gap - 1, first));
        assertTrue(ListenerHealth.shouldRebind(Status.DISCONNECTED, first + gap, first));
    }

    @Test
    public void catchUpStopsAtADayOrAtTheLastClear() {
        assertEquals(900, ListenerHealth.catchUpCutoff(1000, 100, 0));
        assertEquals(950, ListenerHealth.catchUpCutoff(1000, 100, 950));
        assertEquals(900, ListenerHealth.catchUpCutoff(1000, 100, 800));
    }
}
