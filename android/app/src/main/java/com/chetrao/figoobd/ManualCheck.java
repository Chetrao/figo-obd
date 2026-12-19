package com.chetrao.figoobd;

/** Single manual request per logger. Only the polling thread can acknowledge the start. */
final class ManualCheck {
    enum Kind {
        AC("A/C test"), O2("O₂ test"), FULL("Full health check");
        final String label;
        Kind(String label) { this.label = label; }
    }

    private Kind pending, active;
    private long requestedAt;
    private String message = "";

    synchronized void request(Kind kind, long now) {
        if (pending != null || active != null) return;
        pending = kind;
        requestedAt = now;
        message = kind.label + " requested. Waiting for the next car reading.";
    }

    synchronized String text(long now) {
        if (pending != null && now - requestedAt >= 15000)
            finish(pending.label + " did not start within 15 seconds. Check the connection and retry.");
        return message;
    }

    synchronized Kind begin(long now) {
        text(now); // Expire even when the app is in the background.
        if (pending == null) return null;
        active = pending;
        pending = null;
        message = active.label + " running. Stay parked.";
        return active;
    }

    synchronized boolean acRunning() { return active == Kind.AC; }

    synchronized void update(String text) {
        if (active != null) message = text;
    }

    synchronized void finish(String text) {
        if (active != null || pending != null) {
            message = text;
            active = pending = null;
        }
    }
}
