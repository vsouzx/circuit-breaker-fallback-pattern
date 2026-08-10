package com.example.orders.client;

import com.example.orders.client.dto.NotificationRequest;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;

@HttpExchange
public interface NotificationClient {
    @PostExchange("/notifications")
    void notify(@RequestBody NotificationRequest request);
}
