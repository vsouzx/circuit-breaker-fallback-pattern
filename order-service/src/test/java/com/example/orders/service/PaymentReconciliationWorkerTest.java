package com.example.orders.service;

import com.example.orders.client.PaymentClient;
import com.example.orders.client.dto.PaymentResponse;
import com.example.orders.database.model.Order;
import com.example.orders.database.repository.OrderRepository;
import com.example.orders.enums.OrderStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class PaymentReconciliationWorkerTest {

    private Order pendingOrder() {
        return Order.builder()
            .publicId(UUID.randomUUID().toString())
            .sku("SKU-1").quantity(1)
            .amount(new BigDecimal("10.00")).currency("BRL")
            .status(OrderStatus.PAYMENT_PENDING)
            .build();
    }

    @Test
    void approvedReconciliationConfirms() {
        OrderRepository repository = mock(OrderRepository.class);
        ResilienceFacade facade = mock(ResilienceFacade.class);
        PaymentClient client = mock(PaymentClient.class);

        Order order = pendingOrder();
        when(repository.findByStatus(OrderStatus.PAYMENT_PENDING)).thenReturn(List.of(order));
        when(repository.save(any(Order.class))).thenAnswer(i -> i.getArgument(0));
        when(client.charge(any())).thenReturn(new PaymentResponse("APPROVED"));
        when(facade.payment(any(), any())).thenAnswer(i -> ((Supplier<?>) i.getArgument(0)).get());

        new PaymentReconciliationWorker(repository, facade, client).reconcile();

        assertThat(order.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
    }

    @Test
    void stillUnavailableLeavesPending() {
        OrderRepository repository = mock(OrderRepository.class);
        ResilienceFacade facade = mock(ResilienceFacade.class);
        PaymentClient client = mock(PaymentClient.class);

        Order order = pendingOrder();
        when(repository.findByStatus(OrderStatus.PAYMENT_PENDING)).thenReturn(List.of(order));
        // facade returns fallback marker
        when(facade.payment(any(), any()))
            .thenAnswer(i -> ((Supplier<?>) i.getArgument(1)).get());

        new PaymentReconciliationWorker(repository, facade, client).reconcile();

        assertThat(order.getStatus()).isEqualTo(OrderStatus.PAYMENT_PENDING);
    }
}
