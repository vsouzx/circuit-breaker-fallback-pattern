package com.example.orders.controller;

import com.example.orders.controller.dto.CreateOrderRequest;
import com.example.orders.controller.dto.OrderResponse;
import com.example.orders.controller.dto.TrackingView;
import com.example.orders.database.repository.OrderRepository;
import com.example.orders.exception.OrderNotFoundException;
import com.example.orders.service.CreateOrderService;
import com.example.orders.service.TrackingService;
import com.example.orders.service.dto.CreateOrderCommand;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/orders")
@RequiredArgsConstructor
public class OrderController {

    private final CreateOrderService createOrderService;
    private final TrackingService trackingService;
    private final OrderRepository orderRepository;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse create(@Valid @RequestBody CreateOrderRequest request) {
        return OrderResponse.from(createOrderService.create(new CreateOrderCommand(
            request.sku(), request.quantity(), request.amount(), request.currency())));
    }

    @GetMapping("/{publicId}")
    public ResponseEntity<OrderResponse> get(@PathVariable String publicId) {
        return orderRepository.findByPublicId(publicId)
            .map(order -> ResponseEntity.ok(OrderResponse.from(order)))
            .orElseThrow(() -> new OrderNotFoundException(publicId));
    }

    @GetMapping("/{publicId}/tracking")
    public TrackingView tracking(@PathVariable String publicId) {
        return TrackingView.from(trackingService.track(publicId));
    }
}
