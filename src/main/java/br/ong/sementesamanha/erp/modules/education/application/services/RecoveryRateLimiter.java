package br.ong.sementesamanha.erp.modules.education.application.services;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class RecoveryRateLimiter {

    private static final long WINDOW_MILLIS = 60_000L;

    private final int maxRequestsPerMinute;
    private final Map<String, WindowCounter> counters = new ConcurrentHashMap<>();

    public RecoveryRateLimiter(
            @Value("${app.auth.recovery.rate-limit-per-minute:10}") int maxRequestsPerMinute) {
        this.maxRequestsPerMinute = Math.max(1, maxRequestsPerMinute);
    }

    public void checkAllowed(String key) {
        String normalizedKey = (key == null || key.isBlank()) ? "anonymous" : key.trim();
        long now = Instant.now().toEpochMilli();

        WindowCounter counter = counters.compute(normalizedKey, (k, existing) -> {
            if (existing == null || now - existing.windowStartMillis >= WINDOW_MILLIS) {
                return new WindowCounter(now, 1);
            }
            return new WindowCounter(existing.windowStartMillis, existing.count + 1);
        });

        if (counter.count > maxRequestsPerMinute) {
            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "Muitas tentativas. Aguarde um minuto antes de tentar novamente."
            );
        }
    }

    private record WindowCounter(long windowStartMillis, int count) {}
}
