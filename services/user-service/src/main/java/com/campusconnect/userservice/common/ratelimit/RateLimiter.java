package com.campusconnect.userservice.common.ratelimit;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.BucketConfiguration;
import io.github.bucket4j.ConsumptionProbe;
import io.github.bucket4j.distributed.proxy.ProxyManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
@RequiredArgsConstructor
public class RateLimiter {

    private static final long NANOS_PER_SECOND = 1_000_000_000L;

    private final ProxyManager<String> buckets;

    public RateLimitResult tryConsume(String key, long limit, Duration period) {
        BucketConfiguration configuration = BucketConfiguration.builder()
                .addLimit(Bandwidth.builder().capacity(limit).refillIntervally(limit, period).build())
                .build();
        ConsumptionProbe probe = buckets.builder().build(key, configuration).tryConsumeAndReturnRemaining(1);
        if (probe.isConsumed()) {
            return new RateLimitResult(true, 0);
        }
        return new RateLimitResult(false, toSecondsRoundedUp(probe.getNanosToWaitForRefill()));
    }

    public void reset(String key) {
        buckets.removeProxy(key);
    }

    private static long toSecondsRoundedUp(long nanos) {
        return (nanos + NANOS_PER_SECOND - 1) / NANOS_PER_SECOND;
    }
}
