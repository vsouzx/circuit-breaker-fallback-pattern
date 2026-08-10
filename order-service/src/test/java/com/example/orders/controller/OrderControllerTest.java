package com.example.orders.controller;

import com.example.orders.client.dto.TrackingResponse;
import com.example.orders.database.model.Order;
import com.example.orders.database.repository.OrderRepository;
import com.example.orders.enums.OrderStatus;
import com.example.orders.service.CreateOrderService;
import com.example.orders.service.TrackingService;
import com.example.orders.service.dto.CreateOrderCommand;
import io.github.resilience4j.bulkhead.BulkheadFullException;
import io.github.resilience4j.bulkhead.ThreadPoolBulkhead;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(OrderController.class)
class OrderControllerTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean CreateOrderService createOrderService;
    @MockitoBean TrackingService trackingService;
    @MockitoBean OrderRepository orderRepository;

    private Order confirmed() {
        return Order.builder()
            .publicId("ORD-1").sku("SKU-1").quantity(2)
            .amount(new BigDecimal("19.90")).currency("BRL")
            .status(OrderStatus.CONFIRMED)
            .build();
    }

    @Test
    void createReturns201WithStatus() throws Exception {
        when(createOrderService.create(any(CreateOrderCommand.class))).thenReturn(confirmed());

        mvc.perform(post("/orders").contentType(MediaType.APPLICATION_JSON).content("""
                {"sku":"SKU-1","quantity":2,"amount":19.90,"currency":"BRL"}
                """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.orderId").value("ORD-1"))
            .andExpect(jsonPath("$.status").value("CONFIRMED"));
    }

    @Test
    void createRejectsInvalidBodyWith400() throws Exception {
        mvc.perform(post("/orders").contentType(MediaType.APPLICATION_JSON).content("""
                {"sku":"","quantity":0,"amount":-1,"currency":""}
                """))
            .andExpect(status().isBadRequest());
    }

    @Test
    void getReturns404WhenMissing() throws Exception {
        when(orderRepository.findByPublicId(any())).thenReturn(Optional.empty());
        mvc.perform(get("/orders/{id}", UUID.randomUUID().toString()))
            .andExpect(status().isNotFound());
    }

    @Test
    void trackingReturns200() throws Exception {
        when(trackingService.track("ORD-1"))
            .thenReturn(new TrackingResponse("ORD-1", "ACME", "XYZ", "IN_TRANSIT"));
        mvc.perform(get("/orders/{id}/tracking", "ORD-1"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.state").value("IN_TRANSIT"));
    }

    @Test
    void trackingReturns503WhenBulkheadFull() throws Exception {
        when(trackingService.track("ORD-1"))
            .thenThrow(BulkheadFullException.createBulkheadFullException(
                ThreadPoolBulkhead.ofDefaults("tracking")));
        mvc.perform(get("/orders/{id}/tracking", "ORD-1"))
            .andExpect(status().isServiceUnavailable());
    }
}
