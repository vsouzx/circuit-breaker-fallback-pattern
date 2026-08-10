package com.example.orders.client.dto;

public record TrackingResponse(String orderPublicId, String carrier, String trackingCode, String state) {}
