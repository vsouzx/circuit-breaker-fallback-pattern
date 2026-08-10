package com.example.orders.service;

import com.example.orders.client.InventoryClient;
import com.example.orders.client.NotificationClient;
import com.example.orders.client.PaymentClient;
import com.example.orders.client.dto.*;
import com.example.orders.database.model.Order;
import com.example.orders.database.repository.OrderRepository;
import com.example.orders.enums.OrderStatus;
import com.example.orders.exception.PaymentDeclinedException;
import com.example.orders.service.dto.CreateOrderCommand;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class CreateOrderService {

    private final OrderRepository repository;
    private final ResilienceFacade facade;
    private final PaymentClient paymentClient;
    private final InventoryClient inventoryClient;
    private final NotificationClient notificationClient;

    public Order create(CreateOrderCommand command) {
        Order order = repository.save(Order.builder()
            .publicId(UUID.randomUUID().toString())
            .sku(command.sku())
            .quantity(command.quantity())
            .amount(command.amount())
            .currency(command.currency())
            .status(OrderStatus.PENDING)
            .build());

        if (!reserveInventory(order)) {
            return transition(order, OrderStatus.OUT_OF_STOCK);
        }

        OrderStatus paymentOutcome = charge(order);
        if (paymentOutcome == OrderStatus.PAYMENT_FAILED) {
            return transition(order, OrderStatus.PAYMENT_FAILED);
        }
        if (paymentOutcome == OrderStatus.PAYMENT_PENDING) {
            notify(order);
            return transition(order, OrderStatus.PAYMENT_PENDING);
        }

        notify(order);
        return transition(order, OrderStatus.CONFIRMED);
    }

    private boolean reserveInventory(Order order) {
        try {
            InventoryReservationResponse response = facade.inventory(() ->
                inventoryClient.reserve(new InventoryReservationRequest(
                    order.getSku(), order.getQuantity(), order.getPublicId())));
            return response.reserved();
        } catch (Exception e) {
            log.warn("inventory reservation failed after retries -> OUT_OF_STOCK: {}", e.toString());
            return false;
        }
    }

    /** @return CONFIRMED (approved), PAYMENT_PENDING (fallback), or PAYMENT_FAILED (declined). */
    private OrderStatus charge(Order order) {
        try {
            PaymentResponse response = facade.payment(
                () -> paymentClient.charge(new PaymentRequest(
                    order.getPublicId(), order.getAmount(), order.getCurrency())),
                () -> new PaymentResponse("PENDING"));   // fallback marker

            if ("APPROVED".equals(response.status())) {
                return OrderStatus.CONFIRMED;
            }
            if ("DECLINED".equals(response.status())) {
                return OrderStatus.PAYMENT_FAILED;
            }
            return OrderStatus.PAYMENT_PENDING;           // fallback marker "PENDING"
        } catch (PaymentDeclinedException e) {
            return OrderStatus.PAYMENT_FAILED;
        }
    }

    private void notify(Order order) {
        facade.notification(
            () -> notificationClient.notify(new NotificationRequest(
                order.getPublicId(), "EMAIL", "Order " + order.getPublicId() + " update")),
            () -> log.info("notificação adiada para o pedido {}", order.getPublicId()));
    }

    private Order transition(Order order, OrderStatus status) {
        order.setStatus(status);
        return repository.save(order);
    }
}
