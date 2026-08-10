package com.example.orders.service;

import com.example.orders.client.PaymentClient;
import com.example.orders.client.dto.PaymentRequest;
import com.example.orders.client.dto.PaymentResponse;
import com.example.orders.database.model.Order;
import com.example.orders.database.repository.OrderRepository;
import com.example.orders.enums.OrderStatus;
import com.example.orders.exception.PaymentDeclinedException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentReconciliationWorker {

    private final OrderRepository repository;
    private final ResilienceFacade facade;
    private final PaymentClient paymentClient;

    @Scheduled(fixedDelayString = "${resilience.payment.reconciliation.fixed-delay:10000}")
    public void reconcile() {
        for (Order order : repository.findByStatus(OrderStatus.PAYMENT_PENDING)) {
            reconcileOne(order);
        }
    }

    private void reconcileOne(Order order) {
        try {
            PaymentResponse response = facade.payment(
                () -> paymentClient.charge(new PaymentRequest(
                    order.getPublicId(), order.getAmount(), order.getCurrency())),
                () -> new PaymentResponse("PENDING"));

            if ("APPROVED".equals(response.status())) {
                order.setStatus(OrderStatus.CONFIRMED);
                repository.save(order);
            } else if ("DECLINED".equals(response.status())) {
                order.setStatus(OrderStatus.PAYMENT_FAILED);
                repository.save(order);
            }
            // "PENDING" fallback marker -> leave as PAYMENT_PENDING for the next run
        } catch (PaymentDeclinedException e) {
            order.setStatus(OrderStatus.PAYMENT_FAILED);
            repository.save(order);
        }
    }
}
