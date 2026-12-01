package com.tuition.security;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Filter Rate Limiting dùng Bucket4j có cơ chế tự dọn dẹp (eviction) tránh OOM,
 * chống giả mạo X-Forwarded-For và bảo vệ các endpoint nhạy cảm (Login, Register, Upload, Public Link).
 */
@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private static final long BUCKET_TTL_MS = 10 * 60 * 1000L; // 10 phút không hoạt động sẽ xóa
    private static final int MAX_ENTRIES = 10_000;

    @Value("${app.security.trust-proxy:false}")
    private boolean trustProxy;

    @Value("${app.security.rate-limit.login-per-minute:10}")
    private int loginPerMinute;

    @Value("${app.security.rate-limit.register-per-minute:5}")
    private int registerPerMinute;

    private static final class BucketEntry {
        final Bucket bucket;
        volatile long lastAccessedAt;

        BucketEntry(Bucket bucket) {
            this.bucket = bucket;
            this.lastAccessedAt = System.currentTimeMillis();
        }
    }

    private final Map<String, BucketEntry> uploadBuckets = new ConcurrentHashMap<>();
    private final Map<String, BucketEntry> publicBuckets = new ConcurrentHashMap<>();
    private final Map<String, BucketEntry> loginBuckets = new ConcurrentHashMap<>();
    private final Map<String, BucketEntry> registerBuckets = new ConcurrentHashMap<>();
    private final AtomicLong lastCleanupTime = new AtomicLong(System.currentTimeMillis());

    private Bucket createBucket(int capacityPerMinute) {
        Bandwidth limit = Bandwidth.builder()
                .capacity(capacityPerMinute)
                .refillGreedy(capacityPerMinute, Duration.ofMinutes(1))
                .build();
        return Bucket.builder().addLimit(limit).build();
    }

    private String getClientIP(HttpServletRequest request) {
        if (trustProxy) {
            String xfHeader = request.getHeader("X-Forwarded-For");
            if (xfHeader != null && !xfHeader.isBlank()) {
                return xfHeader.split(",")[0].trim();
            }
        }
        return request.getRemoteAddr();
    }

    private Bucket resolveBucket(Map<String, BucketEntry> store, String key, int capacityPerMinute) {
        cleanupIfNeeded(store);
        long now = System.currentTimeMillis();
        BucketEntry entry = store.computeIfAbsent(key, k -> new BucketEntry(createBucket(capacityPerMinute)));
        entry.lastAccessedAt = now;
        return entry.bucket;
    }

    private void cleanupIfNeeded(Map<String, BucketEntry> store) {
        long now = System.currentTimeMillis();
        long prev = lastCleanupTime.get();
        if (store.size() > MAX_ENTRIES || (now - prev > BUCKET_TTL_MS && lastCleanupTime.compareAndSet(prev, now))) {
            store.entrySet().removeIf(e -> now - e.getValue().lastAccessedAt > BUCKET_TTL_MS);
        }
    }

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain
    ) throws ServletException, IOException {

        String path = request.getRequestURI();
        String clientIP = getClientIP(request);

        if (path.equals("/api/auth/login")) {
            Bucket bucket = resolveBucket(loginBuckets, clientIP, loginPerMinute);
            if (!bucket.tryConsume(1)) {
                sendRateLimitError(response, "Thử đăng nhập quá nhiều lần, vui lòng đợi 1 phút");
                return;
            }
        } else if (path.equals("/api/auth/register")) {
            Bucket bucket = resolveBucket(registerBuckets, clientIP, registerPerMinute);
            if (!bucket.tryConsume(1)) {
                sendRateLimitError(response, "Đăng ký quá nhanh, vui lòng thử lại sau 1 phút");
                return;
            }
        } else if (path.startsWith("/api/files/")) {
            Bucket bucket = resolveBucket(uploadBuckets, clientIP, 10);
            if (!bucket.tryConsume(1)) {
                sendRateLimitError(response, "Vui lòng thử lại sau (vượt quá 10 lượt upload / phút)");
                return;
            }
        } else if (path.startsWith("/public/")) {
            Bucket bucket = resolveBucket(publicBuckets, clientIP, 30);
            if (!bucket.tryConsume(1)) {
                sendRateLimitError(response, "Vui lòng thử lại sau (vượt quá 30 lượt xem public / phút)");
                return;
            }
        }

        filterChain.doFilter(request, response);
    }

    private void sendRateLimitError(HttpServletResponse response, String message) throws IOException {
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"message\": \"" + message + "\"}");
    }
}
