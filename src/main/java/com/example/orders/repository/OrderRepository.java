package com.example.orders.repository;

import com.example.orders.model.Order;
import com.example.orders.model.OrderStatus;

import java.util.List;
import java.util.Optional;

public interface OrderRepository {

    Order save(Order order);

    Optional<Order> findById(String id);

    List<Order> findAll();

    List<Order> findByStatus(OrderStatus status);

    void delete(String id);
}
