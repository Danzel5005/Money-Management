package com.dompetjatah.app.autocapture;

/**
 * Decisions about the listener connection, free of Android types so they can be
 * unit tested.
 */
public final class ListenerHealth {

    public enum Status {
        CONNECTED,
        NO_PERMISSION,
        DISCONNECTED
    }

    /** No rebind was requested yet in this process. */
    static final long NEVER = -1;

    /** Android may refuse or drop a rebind, so automatic requests must not loop. */
    static final long MIN_REBIND_GAP_MS = 10 * 1000L;

    private ListenerHealth() {
    }

    static Status status(boolean accessGranted, boolean connected) {
        if (!accessGranted) return Status.NO_PERMISSION;
        return connected ? Status.CONNECTED : Status.DISCONNECTED;
    }

    static boolean shouldRebind(Status status, long now, long lastRequestAt) {
        return status == Status.DISCONNECTED
                && (lastRequestAt == NEVER || now - lastRequestAt >= MIN_REBIND_GAP_MS);
    }

    /**
     * Catch-up reads only what was posted after this moment. Clearing the queue
     * deletes its rows, so older notifications must not refill it.
     */
    static long catchUpCutoff(long now, long windowMs, long pendingClearedAt) {
        return Math.max(now - windowMs, pendingClearedAt);
    }
}
