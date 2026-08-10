package com.example.orders.client.dto;

import java.math.BigDecimal;

public record PaymentRequest(String orderPublicId, BigDecimal amount, String currency) {}
