package com.example.orders.service.dto;

import java.math.BigDecimal;

public record CreateOrderCommand(String sku, int quantity, BigDecimal amount, String currency) {}
