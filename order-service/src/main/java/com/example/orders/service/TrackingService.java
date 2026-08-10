package com.example.orders.service;

import com.example.orders.client.TrackingClient;
import com.example.orders.client.dto.TrackingResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class TrackingService {

    private final ResilienceFacade facade;
    private final TrackingClient trackingClient;

    public TrackingResponse track(String orderPublicId) {
        return facade.tracking(() -> trackingClient.track(orderPublicId));
    }
}
