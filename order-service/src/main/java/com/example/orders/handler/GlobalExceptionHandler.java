package com.example.orders.handler;

import com.example.orders.exception.OrderNotFoundException;
import com.example.orders.exception.OutOfStockException;
import io.github.resilience4j.bulkhead.BulkheadFullException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> handleValidation(MethodArgumentNotValidException e) {
        return body(HttpStatus.BAD_REQUEST, "validation_error",
            e.getBindingResult().getAllErrors().isEmpty()
                ? "invalid request"
                : e.getBindingResult().getAllErrors().get(0).getDefaultMessage());
    }

    @ExceptionHandler(OrderNotFoundException.class)
    public ResponseEntity<Map<String, String>> handleNotFound(OrderNotFoundException e) {
        return body(HttpStatus.NOT_FOUND, "order_not_found", e.getMessage());
    }

    @ExceptionHandler(OutOfStockException.class)
    public ResponseEntity<Map<String, String>> handleOutOfStock(OutOfStockException e) {
        return body(HttpStatus.CONFLICT, "out_of_stock", e.getMessage());
    }

    @ExceptionHandler(BulkheadFullException.class)
    public ResponseEntity<Map<String, String>> handleBulkhead(BulkheadFullException e) {
        return body(HttpStatus.SERVICE_UNAVAILABLE, "tracking_overloaded", e.getMessage());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, String>> handleOther(Exception e) {
        return body(HttpStatus.INTERNAL_SERVER_ERROR, "internal_error", e.getMessage());
    }

    private ResponseEntity<Map<String, String>> body(HttpStatus status, String error, String message) {
        return ResponseEntity.status(status).body(Map.of(
            "error", error,
            "message", message == null ? "" : message));
    }
}
