package com.phlox.simpleserver.auth;

import com.phlox.simpleserver.auth.basic.AuthenticationException;
import java.util.LinkedHashMap;
import java.util.concurrent.TimeUnit;

/** One retry schedule per socket peer. Calls run under the owning auth manager's lock. */
public final class LoginThrottle {
    private static final class State {
        long last;
        int failures;
    }
    private final LinkedHashMap<String,State> clients = new LinkedHashMap<>();
    private long now() { return TimeUnit.NANOSECONDS.toMillis(System.nanoTime()); }

    public void check(String peer) {
        State state = clients.get(peer);
        if (state == null) return;
        long elapsed = now() - state.last;
        if (elapsed >= 300000) {
            clients.remove(peer);
            return;
        }
        long remaining = Math.min(30000L, 1000L << (state.failures - 1)) - elapsed;
        if (remaining > 0) {
            long seconds = (remaining + 999) / 1000;
            throw new AuthenticationException("Editor sign-in paused. Retry in " + seconds
                + (seconds == 1 ? " second." : " seconds."), remaining);
        }
    }

    public void failed(String peer) {
        State state = clients.remove(peer);
        if (state == null) state = new State();
        state.failures = Math.min(6, state.failures + 1);
        state.last = now();
        if (clients.size() >= 1024) clients.remove(clients.keySet().iterator().next());
        clients.put(peer, state);
    }

    public void succeeded(String peer) { clients.remove(peer); }
}
