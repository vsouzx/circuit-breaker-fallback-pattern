package com.example.orders.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@Getter
@Setter
@ConfigurationProperties(prefix = "resilience")
public class ResilienceProperties {

    private Payment payment = new Payment();
    private Inventory inventory = new Inventory();
    private Tracking tracking = new Tracking();
    private Notification notification = new Notification();

    @Getter @Setter
    public static class Payment {
        private Timeout timeout = new Timeout();
        private CircuitBreaker circuitbreaker = new CircuitBreaker();
        private Retry retry = new Retry();
    }

    @Getter @Setter
    public static class Timeout {
        private boolean enabled = true;
        private Duration duration = Duration.ofMillis(800);
    }

    @Getter @Setter
    public static class CircuitBreaker {
        private boolean enabled = true;
        private int slidingWindowSize = 20;
        private float failureRateThreshold = 50f;
        private Duration waitDurationOpen = Duration.ofSeconds(10);
        private int permittedCallsHalfOpen = 3;
    }

    @Getter @Setter
    public static class Retry {
        private boolean enabled = true;
        private int maxAttempts = 3;
        private Duration waitDuration = Duration.ofMillis(200);
        private double multiplier = 2.0;
        private double jitter = 0.5;
    }

    @Getter @Setter
    public static class Inventory {
        private Retry retry = new Retry();
    }

    @Getter @Setter
    public static class Tracking {
        private Bulkhead bulkhead = new Bulkhead();
    }

    @Getter @Setter
    public static class Bulkhead {
        private boolean enabled = true;
        private int coreSize = 4;
        private int maxSize = 4;
        private int queueCapacity = 2;
    }

    @Getter @Setter
    public static class Notification {
        private Fallback fallback = new Fallback();
    }

    @Getter @Setter
    public static class Fallback {
        private boolean enabled = true;
    }
}
