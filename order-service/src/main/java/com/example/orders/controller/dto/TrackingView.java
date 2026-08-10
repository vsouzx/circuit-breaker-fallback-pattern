package com.example.orders.controller.dto;

import com.example.orders.client.dto.TrackingResponse;

public record TrackingView(String orderId, String carrier, String trackingCode, String state) {

    public static TrackingView from(TrackingResponse r) {
        return new TrackingView(r.orderPublicId(), r.carrier(), r.trackingCode(), r.state());
    }
}
