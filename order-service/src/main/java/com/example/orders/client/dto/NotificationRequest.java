package com.example.orders.client.dto;

public record NotificationRequest(String orderPublicId, String channel, String message) {}
