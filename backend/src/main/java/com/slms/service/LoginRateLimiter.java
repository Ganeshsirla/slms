package com.slms.service;

import com.slms.exception.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Simple fixed-window limiter keyed by email+IP. A production system would use
 * Redis so the limit is shared across instances; for a single-node academic
 * deployment an in-memory map is sufficient and easy to defend.
 */
@Component
public class LoginRateLimiter {

    private final Map<String, Deque<Instant>> failures = new ConcurrentHashMap<>();
    private final int maxAttempts;
    private final long windowSeconds;

    public LoginRateLimiter(@Value("${app.login.max-attempts:5}") int maxAttempts,
                            @Value("${app.login.window-minutes:5}") long windowMinutes) {
        this.maxAttempts = maxAttempts;
        this.windowSeconds = windowMinutes * 60;
    }

    public void check(String email, String ip) {
        Deque<Instant> attempts = failures.get(key(email, ip));
        if (attempts == null) {
            return;
        }
        synchronized (attempts) {
            prune(attempts);
            if (attempts.size() >= maxAttempts) {
                throw new ApiException(HttpStatus.TOO_MANY_REQUESTS,
                        "Too many failed sign-in attempts. Try again in a few minutes.");
            }
        }
    }

    public void fail(String email, String ip) {
        Deque<Instant> attempts = failures.computeIfAbsent(key(email, ip), k -> new ArrayDeque<>());
        synchronized (attempts) {
            prune(attempts);
            attempts.addLast(Instant.now());
        }
    }

    public void success(String email, String ip) {
        failures.remove(key(email, ip));
    }

    private void prune(Deque<Instant> attempts) {
        Instant cutoff = Instant.now().minusSeconds(windowSeconds);
        while (!attempts.isEmpty() && attempts.peekFirst().isBefore(cutoff)) {
            attempts.removeFirst();
        }
    }

    private String key(String email, String ip) {
        return (email == null ? "" : email.toLowerCase()) + "|" + (ip == null ? "" : ip);
    }
}
