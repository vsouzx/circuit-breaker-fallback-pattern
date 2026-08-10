package com.example.orders.service;

import com.example.orders.config.ResilienceConfig;
import com.example.orders.config.ResilienceProperties;
import com.example.orders.exception.PaymentDeclinedException;
import io.github.resilience4j.bulkhead.BulkheadFullException;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.*;

class ResilienceFacadeTest {

    private ResilienceFacade facadeWith(ResilienceProperties props) {
        ResilienceConfig config = new ResilienceConfig(props);
        return new ResilienceFacade(
            props,
            config.circuitBreakerRegistry(),
            config.retryRegistry(),
            config.timeLimiterRegistry(),
            config.threadPoolBulkheadRegistry(),
            config.timeLimiterScheduler(),
            config.paymentExecutor());
    }

    private ResilienceProperties defaults() {
        return new ResilienceProperties(); // all patterns enabled with spec initial values
    }

    @Test
    void paymentTimeoutTriggersFallback() {
        ResilienceProperties props = defaults();
        props.getPayment().getTimeout().setDuration(java.time.Duration.ofMillis(100));
        props.getPayment().getCircuitbreaker().setEnabled(false);
        props.getPayment().getRetry().setEnabled(false);
        ResilienceFacade facade = facadeWith(props);

        String result = facade.payment(() -> {
            sleep(500);
            return "ok";
        }, () -> "fallback");

        assertThat(result).isEqualTo("fallback");
    }

    @Test
    void paymentDeclineIsRethrownNotFallenBack() {
        ResilienceProperties props = defaults();
        props.getPayment().getRetry().setEnabled(false);
        ResilienceFacade facade = facadeWith(props);

        assertThatThrownBy(() ->
            facade.payment(() -> { throw new PaymentDeclinedException("declined"); },
                () -> "fallback"))
            .isInstanceOf(PaymentDeclinedException.class);
    }

    @Test
    void inventoryRetriesThenSucceeds() {
        ResilienceProperties props = defaults();
        ResilienceFacade facade = facadeWith(props);
        AtomicInteger calls = new AtomicInteger();

        String result = facade.inventory(() -> {
            if (calls.incrementAndGet() < 3) {
                throw new org.springframework.web.client.HttpServerErrorException(
                    org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE);
            }
            return "reserved";
        });

        assertThat(result).isEqualTo("reserved");
        assertThat(calls.get()).isEqualTo(3);
    }

    @Test
    void inventoryBypassesRetryWhenDisabled() {
        ResilienceProperties props = defaults();
        props.getInventory().getRetry().setEnabled(false);
        ResilienceFacade facade = facadeWith(props);
        AtomicInteger calls = new AtomicInteger();

        assertThatThrownBy(() -> facade.inventory(() -> {
            calls.incrementAndGet();
            throw new org.springframework.web.client.HttpServerErrorException(
                org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE);
        })).isInstanceOf(org.springframework.web.client.HttpServerErrorException.class);
        assertThat(calls.get()).isEqualTo(1);
    }

    @Test
    void trackingBulkheadRejectsWhenSaturated() throws InterruptedException {
        ResilienceProperties props = defaults();
        // core 1 / max 1 / queue 1 saturates immediately
        props.getTracking().getBulkhead().setCoreSize(1);
        props.getTracking().getBulkhead().setMaxSize(1);
        props.getTracking().getBulkhead().setQueueCapacity(1);
        ResilienceFacade facade = facadeWith(props);

        CountDownLatch hold = new CountDownLatch(1);
        CountDownLatch started = new CountDownLatch(1);
        // occupy the single worker
        new Thread(() -> {
            try {
                facade.tracking(() -> { started.countDown(); await(hold); return "busy"; });
            } catch (Exception ignored) { }
        }).start();
        started.await();

        // fill the queue slot
        new Thread(() -> {
            try { facade.tracking(() -> { await(hold); return "queued"; }); } catch (Exception ignored) { }
        }).start();
        sleep(100);

        assertThatThrownBy(() -> facade.tracking(() -> "rejected"))
            .isInstanceOf(BulkheadFullException.class);
        hold.countDown();
    }

    @Test
    void notificationFallbackSwallowsFailure() {
        ResilienceProperties props = defaults();
        ResilienceFacade facade = facadeWith(props);
        AtomicInteger fallback = new AtomicInteger();

        facade.notification(() -> { throw new RuntimeException("down"); }, fallback::incrementAndGet);

        assertThat(fallback.get()).isEqualTo(1);
    }

    private static void sleep(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    private static void await(CountDownLatch latch) {
        try { latch.await(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }
}
