package com.example.orders.enums;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class OrderStatusTest {
    @Test
    void definesTheFiveLifecycleStates() {
        assertThat(OrderStatus.values())
            .containsExactly(
                OrderStatus.PENDING,
                OrderStatus.CONFIRMED,
                OrderStatus.PAYMENT_PENDING,
                OrderStatus.PAYMENT_FAILED,
                OrderStatus.OUT_OF_STOCK);
    }
}
