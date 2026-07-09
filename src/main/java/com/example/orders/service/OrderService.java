package com.example.orders.service;

import com.example.orders.dto.CreateOrderRequest;
import com.example.orders.exception.InvalidOrderOperationException;
import com.example.orders.exception.OrderNotFoundException;
import com.example.orders.model.Order;
import com.example.orders.model.OrderItem;
import com.example.orders.model.OrderStatus;
import com.example.orders.repository.OrderRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

@Service
public class OrderService {

    private final OrderRepository repository;

    public OrderService(OrderRepository repository) {
        this.repository = repository;
    }

    public Order createOrder(CreateOrderRequest request) {
        Order order = new Order(request.getCustomerName(), request.getCustomerEmail(), request.getItems());
        return repository.save(order);
    }

    public Order getOrder(String id) {
        return repository.findById(id)
                .orElseThrow(() -> new OrderNotFoundException(id));
    }

    public List<Order> listOrders(OrderStatus status) {
        return status == null ? repository.findAll() : repository.findByStatus(status);
    }

    public Order updateStatus(String id, OrderStatus newStatus) {
        Order order = getOrder(id);
        order.setStatus(newStatus);
        order.setUpdatedAt(Instant.now());
        return repository.save(order);
    }

    public Order cancelOrder(String id) {
        Order order = getOrder(id);
        if (order.getStatus() != OrderStatus.PENDING) {
            throw new InvalidOrderOperationException(
                    "Only PENDING orders can be cancelled. Current status: " + order.getStatus());
        }
        order.setStatus(OrderStatus.CANCELLED);
        order.setUpdatedAt(Instant.now());
        return repository.save(order);
    }

    public int promotePendingToProcessing() {
        List<Order> pending = repository.findByStatus(OrderStatus.PENDING);
        int promoted = 0;
        Instant now = Instant.now();
        for (Order order : pending) {
            order.setStatus(OrderStatus.PROCESSING);
            order.setUpdatedAt(now);
            repository.save(order);
            promoted++;
        }
        return promoted;
    }
}
