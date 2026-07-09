package com.example.orders.scheduler;

import com.example.orders.service.OrderService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class OrderProcessingScheduler {

    private static final Logger log = LoggerFactory.getLogger(OrderProcessingScheduler.class);

    private final OrderService orderService;

    public OrderProcessingScheduler(OrderService orderService) {
        this.orderService = orderService;
    }

    @Scheduled(fixedDelayString = "${orders.scheduler.interval-ms:300000}")
    public void promotePendingOrders() {
        int promoted = orderService.promotePendingToProcessing();
        if (promoted > 0) {
            log.info("Promoted {} PENDING order(s) to PROCESSING", promoted);
        }
    }
}
