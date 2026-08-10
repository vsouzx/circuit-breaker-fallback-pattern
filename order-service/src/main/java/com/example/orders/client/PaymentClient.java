package com.example.orders.client;

import com.example.orders.client.dto.PaymentRequest;
import com.example.orders.client.dto.PaymentResponse;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;

@HttpExchange
public interface PaymentClient {
    @PostExchange("/payments")
    PaymentResponse charge(@RequestBody PaymentRequest request);
}
