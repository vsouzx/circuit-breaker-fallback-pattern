package com.example.orders.service;

import com.example.orders.config.ResilienceProperties;
import com.example.orders.exception.PaymentDeclinedException;
import io.github.resilience4j.bulkhead.BulkheadFullException;
import io.github.resilience4j.bulkhead.ThreadPoolBulkhead;
import io.github.resilience4j.bulkhead.ThreadPoolBulkheadRegistry;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryRegistry;
import io.github.resilience4j.timelimiter.TimeLimiter;
import io.github.resilience4j.timelimiter.TimeLimiterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.concurrent.*;
import java.util.function.Supplier;

@Slf4j
@Component
@RequiredArgsConstructor
public class ResilienceFacade {

    private final ResilienceProperties props;
    private final CircuitBreakerRegistry circuitBreakerRegistry;
    private final RetryRegistry retryRegistry;
    private final TimeLimiterRegistry timeLimiterRegistry;
    private final ThreadPoolBulkheadRegistry threadPoolBulkheadRegistry;
    private final ScheduledExecutorService timeLimiterScheduler;
    private final ExecutorService paymentExecutor;

    public <T> T payment(Supplier<T> call, Supplier<T> fallback) {
        try {
            return decoratePayment(call).call();
        } catch (PaymentDeclinedException e) {
            throw e;                                   // definitive decline: propagate
        } catch (CallNotPermittedException e) {
            log.warn("payment circuit open -> fallback (PAYMENT_PENDING)");
            return fallback.get();
        } catch (TimeoutException e) {
            log.warn("payment timed out -> fallback (PAYMENT_PENDING)");
            return fallback.get();
        } catch (Exception e) {
            log.warn("payment transient failure -> fallback (PAYMENT_PENDING): {}", e.toString());
            return fallback.get();
        }
    }

    private <T> Callable<T> decoratePayment(Supplier<T> call) {
        Callable<T> callable;
        if (props.getPayment().getTimeout().isEnabled()) {
            TimeLimiter timeLimiter = timeLimiterRegistry.timeLimiter("payment");
            callable = TimeLimiter.decorateFutureSupplier(timeLimiter,
                () -> CompletableFuture.supplyAsync(call, paymentExecutor));
        } else {
            callable = call::get;
        }
        if (props.getPayment().getCircuitbreaker().isEnabled()) {
            CircuitBreaker cb = circuitBreakerRegistry.circuitBreaker("payment");
            callable = CircuitBreaker.decorateCallable(cb, callable);
        }
        if (props.getPayment().getRetry().isEnabled()) {
            Retry retry = retryRegistry.retry("payment");
            callable = Retry.decorateCallable(retry, callable);
        }
        return callable;
    }

    public <T> T inventory(Supplier<T> call) {
        if (!props.getInventory().getRetry().isEnabled()) {
            return call.get();
        }
        Retry retry = retryRegistry.retry("inventory");
        return Retry.decorateSupplier(retry, call).get();
    }

    public <T> T tracking(Supplier<T> call) {
        if (!props.getTracking().getBulkhead().isEnabled()) {
            return call.get();
        }
        ThreadPoolBulkhead bulkhead = threadPoolBulkheadRegistry.bulkhead("tracking");
        try {
            CompletionStage<T> stage = ThreadPoolBulkhead
                .decorateSupplier(bulkhead, call).get();     // may throw BulkheadFullException
            return stage.toCompletableFuture().join();
        } catch (BulkheadFullException e) {
            throw e;
        }
    }

    public void notification(Runnable call, Runnable fallback) {
        if (!props.getNotification().getFallback().isEnabled()) {
            call.run();
            return;
        }
        try {
            call.run();
        } catch (Exception e) {
            log.warn("notification failed -> notificação adiada: {}", e.toString());
            fallback.run();
        }
    }
}
