package com.example.orders.database.repository;

import com.example.orders.database.model.Order;
import com.example.orders.enums.OrderStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class OrderRepositoryTest {

    @Container
    @ServiceConnection
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0");

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        r.add("spring.flyway.enabled", () -> true);
        r.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
    }

    @Autowired
    OrderRepository repository;

    @Test
    void persistsDefaultsStatusToPendingAndFindsByPublicId() {
        Order saved = repository.save(Order.builder()
            .publicId(UUID.randomUUID().toString())
            .sku("SKU-1").quantity(2)
            .amount(new BigDecimal("19.90")).currency("BRL")
            .build());

        assertThat(saved.getStatus()).isEqualTo(OrderStatus.PENDING);
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(repository.findByPublicId(saved.getPublicId())).isPresent();
    }

    @Test
    void findsByStatus() {
        repository.save(Order.builder()
            .publicId(UUID.randomUUID().toString())
            .sku("SKU-2").quantity(1)
            .amount(new BigDecimal("5.00")).currency("BRL")
            .status(OrderStatus.PAYMENT_PENDING)
            .build());

        assertThat(repository.findByStatus(OrderStatus.PAYMENT_PENDING)).isNotEmpty();
    }
}
