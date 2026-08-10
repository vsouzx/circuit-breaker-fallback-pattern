package com.example.orders.service;

import com.example.orders.client.*;
import com.example.orders.client.dto.*;
import com.example.orders.database.model.Order;
import com.example.orders.database.repository.OrderRepository;
import com.example.orders.enums.OrderStatus;
import com.example.orders.exception.PaymentDeclinedException;
import com.example.orders.service.dto.CreateOrderCommand;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class CreateOrderServiceTest {

    OrderRepository repository;
    ResilienceFacade facade;
    PaymentClient paymentClient;
    InventoryClient inventoryClient;
    NotificationClient notificationClient;
    CreateOrderService service;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        repository = mock(OrderRepository.class);
        facade = mock(ResilienceFacade.class);
        paymentClient = mock(PaymentClient.class);
        inventoryClient = mock(InventoryClient.class);
        notificationClient = mock(NotificationClient.class);
        service = new CreateOrderService(repository, facade,
            paymentClient, inventoryClient, notificationClient);

        // repository.save returns its argument
        when(repository.save(any(Order.class))).thenAnswer(i -> i.getArgument(0));
        // facade.inventory/payment execute the supplied call by default
        when(facade.inventory(any())).thenAnswer(i -> ((Supplier<?>) i.getArgument(0)).get());
        when(facade.payment(any(), any())).thenAnswer(i -> ((Supplier<?>) i.getArgument(0)).get());
        doAnswer(i -> { ((Runnable) i.getArgument(0)).run(); return null; })
            .when(facade).notification(any(), any());
    }

    private CreateOrderCommand cmd() {
        return new CreateOrderCommand("SKU-1", 2, new BigDecimal("19.90"), "BRL");
    }

    @Test
    void happyPathConfirms() {
        when(inventoryClient.reserve(any())).thenReturn(new InventoryReservationResponse(true));
        when(paymentClient.charge(any())).thenReturn(new PaymentResponse("APPROVED"));

        Order result = service.create(cmd());

        assertThat(result.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
        verify(notificationClient).notify(any());
    }

    @Test
    void notReservedBecomesOutOfStockAndSkipsPayment() {
        when(inventoryClient.reserve(any())).thenReturn(new InventoryReservationResponse(false));

        Order result = service.create(cmd());

        assertThat(result.getStatus()).isEqualTo(OrderStatus.OUT_OF_STOCK);
        verifyNoInteractions(paymentClient);
    }

    @Test
    void paymentFallbackBecomesPaymentPending() {
        when(inventoryClient.reserve(any())).thenReturn(new InventoryReservationResponse(true));
        // facade.payment returns the fallback value. Use doAnswer/when so re-stubbing does
        // not re-invoke the method against the existing default answer (which would NPE).
        doAnswer(i -> ((Supplier<?>) i.getArgument(1)).get())
            .when(facade).payment(any(), any());

        Order result = service.create(cmd());

        assertThat(result.getStatus()).isEqualTo(OrderStatus.PAYMENT_PENDING);
    }

    @Test
    void paymentDeclinedBecomesPaymentFailed() {
        when(inventoryClient.reserve(any())).thenReturn(new InventoryReservationResponse(true));
        doThrow(new PaymentDeclinedException("declined"))
            .when(facade).payment(any(), any());

        Order result = service.create(cmd());

        assertThat(result.getStatus()).isEqualTo(OrderStatus.PAYMENT_FAILED);
    }

    @Test
    void notificationFailureDoesNotBreakOrder() {
        when(inventoryClient.reserve(any())).thenReturn(new InventoryReservationResponse(true));
        when(paymentClient.charge(any())).thenReturn(new PaymentResponse("APPROVED"));
        // facade.notification runs the fallback instead of the call
        doAnswer(i -> { ((Runnable) i.getArgument(1)).run(); return null; })
            .when(facade).notification(any(), any());

        Order result = service.create(cmd());

        assertThat(result.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
    }
}
