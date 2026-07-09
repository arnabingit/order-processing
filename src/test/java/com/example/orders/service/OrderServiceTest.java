package com.example.orders.service;

import com.example.orders.dto.CreateOrderRequest;
import com.example.orders.exception.InvalidOrderOperationException;
import com.example.orders.exception.OrderNotFoundException;
import com.example.orders.model.Order;
import com.example.orders.model.OrderItem;
import com.example.orders.model.OrderStatus;
import com.example.orders.repository.OrderRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private OrderRepository repository;

    @InjectMocks
    private OrderService orderService;

    private CreateOrderRequest sampleRequest() {
        CreateOrderRequest request = new CreateOrderRequest();
        request.setCustomerName("Alice");
        request.setCustomerEmail("alice@example.com");
        request.setItems(List.of(new OrderItem("Book", 2, new BigDecimal("9.99"))));
        return request;
    }

    @Test
    void createOrder_persistsPendingOrder() {
        Order saved = new Order("Alice", "alice@example.com",
                List.of(new OrderItem("Book", 2, new BigDecimal("9.99"))));
        when(repository.save(any(Order.class))).thenReturn(saved);

        Order result = orderService.createOrder(sampleRequest());

        assertEquals(OrderStatus.PENDING, result.getStatus());
        assertEquals(0, new BigDecimal("19.98").compareTo(result.getTotalAmount()));
        verify(repository).save(any(Order.class));
    }

    @Test
    void getOrder_throwsWhenMissing() {
        when(repository.findById("missing")).thenReturn(Optional.empty());
        assertThrows(OrderNotFoundException.class, () -> orderService.getOrder("missing"));
    }

    @Test
    void cancelOrder_succeedsWhenPending() {
        Order order = new Order("Alice", "alice@example.com",
                List.of(new OrderItem("Book", 1, new BigDecimal("5.00"))));
        when(repository.findById(order.getId())).thenReturn(Optional.of(order));
        when(repository.save(any(Order.class))).thenReturn(order);

        Order cancelled = orderService.cancelOrder(order.getId());

        assertEquals(OrderStatus.CANCELLED, cancelled.getStatus());
    }

    @Test
    void cancelOrder_rejectsWhenNotPending() {
        Order order = new Order("Alice", "alice@example.com",
                List.of(new OrderItem("Book", 1, new BigDecimal("5.00"))));
        order.setStatus(OrderStatus.SHIPPED);
        when(repository.findById(order.getId())).thenReturn(Optional.of(order));

        assertThrows(InvalidOrderOperationException.class, () -> orderService.cancelOrder(order.getId()));
    }

    @Test
    void promotePendingToProcessing_updatesOnlyPendingOrders() {
        Order pending = new Order("A", "a@x.com", List.of(new OrderItem("X", 1, new BigDecimal("1.00"))));
        Order shipped = new Order("B", "b@x.com", List.of(new OrderItem("Y", 1, new BigDecimal("1.00"))));
        shipped.setStatus(OrderStatus.SHIPPED);
        when(repository.findByStatus(OrderStatus.PENDING)).thenReturn(List.of(pending));
        when(repository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        int promoted = orderService.promotePendingToProcessing();

        assertEquals(1, promoted);
        assertEquals(OrderStatus.PROCESSING, pending.getStatus());
        assertEquals(OrderStatus.SHIPPED, shipped.getStatus());
    }
}
