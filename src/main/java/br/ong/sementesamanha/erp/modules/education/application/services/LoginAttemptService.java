package br.ong.sementesamanha.erp.modules.education.application.services;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Protege o endpoint de login contra ataques de força bruta e password spraying
 * aplicando bloqueio temporário com backoff exponencial por usuário e por IP.
 */
@Service
public class LoginAttemptService {

    private static final int MAX_ENTRIES = 10_000;
    private static final long STALE_WINDOW_MILLIS = 3_600_000L;

    private final int maxUserAttempts;
    private final int maxIpAttempts;
    private final long baseLockMillis;
    private final long maxLockMillis;
    private final Clock clock;
    private final Map<String, AttemptState> attempts = new ConcurrentHashMap<>();

    @Autowired
    public LoginAttemptService(
            @Value("${app.auth.login.max-attempts:5}") int maxUserAttempts,
            @Value("${app.auth.login.max-ip-attempts:20}") int maxIpAttempts,
            @Value("${app.auth.login.base-lock-seconds:60}") long baseLockSeconds,
            @Value("${app.auth.login.max-lock-seconds:900}") long maxLockSeconds) {
        this(maxUserAttempts, maxIpAttempts, baseLockSeconds, maxLockSeconds, Clock.systemUTC());
    }

    LoginAttemptService(
            int maxUserAttempts,
            int maxIpAttempts,
            long baseLockSeconds,
            long maxLockSeconds,
            Clock clock) {
        this.maxUserAttempts = Math.max(1, maxUserAttempts);
        this.maxIpAttempts = Math.max(1, maxIpAttempts);
        this.baseLockMillis = Math.max(1L, baseLockSeconds) * 1_000L;
        this.maxLockMillis = Math.max(this.baseLockMillis, maxLockSeconds * 1_000L);
        this.clock = clock;
    }

    public void checkAllowed(String login, String clientIp) {
        long now = clock.millis();
        checkKeyAllowed(userKey(login), now);
        checkKeyAllowed(ipKey(clientIp), now);
    }

    public void recordFailure(String login, String clientIp) {
        long now = clock.millis();
        evictIfNeeded(now);
        recordKeyFailure(userKey(login), maxUserAttempts, now);
        recordKeyFailure(ipKey(clientIp), maxIpAttempts, now);
    }

    public void recordSuccess(String login, String clientIp) {
        String uKey = userKey(login);
        if (uKey != null) {
            attempts.remove(uKey);
        }
        String iKey = ipKey(clientIp);
        if (iKey != null) {
            attempts.remove(iKey);
        }
    }

    private void checkKeyAllowed(String key, long now) {
        if (key == null) {
            return;
        }
        AttemptState state = attempts.get(key);
        if (state != null && state.blockedUntilMillis > now) {
            long remainingSeconds = Math.max(1L, (state.blockedUntilMillis - now + 999L) / 1_000L);
            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "Muitas tentativas de login. Tente novamente em " + remainingSeconds + " segundos."
            );
        }
    }

    private void recordKeyFailure(String key, int threshold, long now) {
        if (key == null) {
            return;
        }
        attempts.compute(key, (k, existing) -> {
            if (existing == null || (now - existing.lastAttemptMillis) > STALE_WINDOW_MILLIS) {
                int failures = 1;
                long blockedUntil = failures >= threshold ? now + baseLockMillis : 0L;
                return new AttemptState(failures, blockedUntil, now);
            }
            int failures = existing.failures + 1;
            long blockedUntil = existing.blockedUntilMillis;
            if (failures >= threshold && now >= existing.blockedUntilMillis) {
                int exponent = Math.min(10, failures - threshold);
                long lockDuration = Math.min(maxLockMillis, baseLockMillis << exponent);
                blockedUntil = now + lockDuration;
            }
            return new AttemptState(failures, blockedUntil, now);
        });
    }

    private void evictIfNeeded(long now) {
        if (attempts.size() < MAX_ENTRIES) {
            return;
        }
        attempts.entrySet().removeIf(entry ->
                (now - entry.getValue().lastAttemptMillis) > STALE_WINDOW_MILLIS
                        && entry.getValue().blockedUntilMillis <= now);
        if (attempts.size() >= MAX_ENTRIES) {
            attempts.clear();
        }
    }

    private static String userKey(String login) {
        if (login == null || login.isBlank()) {
            return null;
        }
        return "user:" + login.trim().toLowerCase();
    }

    private static String ipKey(String clientIp) {
        if (clientIp == null || clientIp.isBlank()) {
            return null;
        }
        return "ip:" + clientIp.trim();
    }

    private record AttemptState(int failures, long blockedUntilMillis, long lastAttemptMillis) {}

    Instant now() {
        return clock.instant();
    }
}
