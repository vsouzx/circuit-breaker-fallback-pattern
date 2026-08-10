package com.example.orders.database.repository;

import com.example.orders.database.model.Order;
import com.example.orders.enums.OrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, Long> {
    Optional<Order> findByPublicId(String publicId);
    List<Order> findByStatus(OrderStatus status);
}
