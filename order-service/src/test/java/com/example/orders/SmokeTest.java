package com.example.orders;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class SmokeTest {
    @Test
    void buildToolchainIsWired() {
        assertThat(OrderServiceApplication.class.getPackageName())
            .isEqualTo("com.example.orders");
    }
}
