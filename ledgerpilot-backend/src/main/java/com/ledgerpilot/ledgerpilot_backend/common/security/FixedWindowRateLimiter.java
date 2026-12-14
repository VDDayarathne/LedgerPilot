package com.ledgerpilot.ledgerpilot_backend.common.security;

import com.ledgerpilot.ledgerpilot_backend.common.api.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.time.*;
import java.util.concurrent.*;

@Component
public class FixedWindowRateLimiter {
    private record Bucket(long expiresAt, int count) {
    }

    private final ConcurrentMap<String, Bucket> buckets = new ConcurrentHashMap<>();

    public void check(String key, int limit, Duration window) {
        long now = System.currentTimeMillis();
        if(buckets.size()>=10_000){buckets.entrySet().removeIf(e->e.getValue().expiresAt()<=now);if(!buckets.containsKey(key)&&buckets.size()>=10_000)throw new ApiException(HttpStatus.TOO_MANY_REQUESTS,"RATE_LIMITED","Too many attempts. Please try again later.");}
        Bucket b = buckets.compute(key, (k, v) -> v == null || v.expiresAt() <= now ? new Bucket(now+window.toMillis(), 1) : new Bucket(v.expiresAt(), Math.min(v.count()+1,limit+1)));
        if (b.count() > limit)
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMITED", "Too many attempts. Please try again later.");
    }
}
