package com.example.orders.client.dto;

public record InventoryReservationRequest(String sku, int quantity, String orderPublicId) {}
