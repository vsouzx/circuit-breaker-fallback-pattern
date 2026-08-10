package com.example.orders.client;

import com.example.orders.client.dto.TrackingResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

@HttpExchange
public interface TrackingClient {
    @GetExchange("/tracking/{orderPublicId}")
    TrackingResponse track(@PathVariable String orderPublicId);
}
