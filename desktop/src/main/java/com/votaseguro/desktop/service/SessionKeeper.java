package com.votaseguro.desktop.service;

import com.votaseguro.desktop.api.ApiException;
import com.votaseguro.desktop.api.AuthApi;
import com.votaseguro.desktop.api.ConnectionException;
import com.votaseguro.desktop.api.dto.TokenResponse;
import com.votaseguro.desktop.session.Session;
import java.time.Duration;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Keeps the desktop session open while the app runs. Every minute it sends a heartbeat (the auth service ends a
 * session after 5 minutes without one) and, when the token has less than five minutes left, asks for a new token
 * instead. When the service answers that the session ended (closed by an administrator, a role change or
 * inactivity), or the token expired because the network was down, it calls {@code onEnded} once.
 */
public class SessionKeeper {

    static final Duration INTERVAL = Duration.ofMinutes(1);
    static final Duration REFRESH_BEFORE_EXPIRY = Duration.ofMinutes(5);

    private final AuthApi authApi;
    private final Session session;
    private final Runnable onEnded;
    private ScheduledExecutorService scheduler;
    private volatile boolean ended;

    public SessionKeeper(AuthApi authApi, Session session, Runnable onEnded) {
        this.authApi = authApi;
        this.session = session;
        this.onEnded = onEnded;
    }

    public synchronized void start() {
        stop();
        ended = false;
        scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "votaseguro-session");
            thread.setDaemon(true);
            return thread;
        });
        scheduler.scheduleWithFixedDelay(this::beat, INTERVAL.toSeconds(), INTERVAL.toSeconds(), TimeUnit.SECONDS);
    }

    public synchronized void stop() {
        if (scheduler != null) {
            scheduler.shutdownNow();
            scheduler = null;
        }
    }

    /**
     * One heartbeat or refresh. Public so it can be tested without waiting a minute.
     */
    public void beat() {
        if (ended) {
            return;
        }
        Session.Current current = session.current().orElse(null);
        if (current == null) {
            end();
            return;
        }
        try {
            if (session.remaining().compareTo(REFRESH_BEFORE_EXPIRY) < 0) {
                TokenResponse token = authApi.refresh(current.accessToken());
                session.replaceToken(token.accessToken(), token.expiresAt(), current.mustChangePassword());
            } else {
                authApi.heartbeat(current.accessToken());
            }
        } catch (ApiException ex) {
            if (ex.status() == 401) {
                end();
            }
        } catch (ConnectionException ignored) {
            // No connection right now: try again in a minute.
        }
    }

    private void end() {
        ended = true;
        stop();
        onEnded.run();
    }
}
