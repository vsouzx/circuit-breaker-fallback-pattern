package com.example.orders.client;

import com.example.orders.client.dto.InventoryReservationRequest;
import com.example.orders.client.dto.InventoryReservationResponse;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;

@HttpExchange
public interface InventoryClient {
    @PostExchange("/inventory/reservations")
    InventoryReservationResponse reserve(@RequestBody InventoryReservationRequest request);
}
