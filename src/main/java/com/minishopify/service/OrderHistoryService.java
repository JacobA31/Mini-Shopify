package com.minishopify.service;

import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.minishopify.dto.OrderLineView;
import com.minishopify.dto.OrderView;
import com.minishopify.exception.OrderNotFoundException;
import com.minishopify.model.CustomerOrder;
import com.minishopify.model.OrderLine;
import com.minishopify.model.Product;
import com.minishopify.repository.CustomerOrderRepository;

/** A logged-in customer's past orders. Customers only ever see the orders they placed. */
@Service
public class OrderHistoryService {

    private final CustomerOrderRepository orderRepository;

    public OrderHistoryService(CustomerOrderRepository orderRepository) {
        this.orderRepository = orderRepository;
    }

    /** All of this customer's orders, newest first. */
    @Transactional(readOnly = true)
    public List<OrderView> getOrders(String customerUsername) {
        Objects.requireNonNull(customerUsername, "customerUsername");
        return orderRepository.findByCustomerUsernameOrderByPlacedAtDescIdDesc(customerUsername).stream()
                .map(OrderHistoryService::toView)
                .toList();
    }

    /**
     * One of this customer's orders. Another customer's order is reported as not found (404),
     * so nobody can find out which order numbers exist.
     */
    @Transactional(readOnly = true)
    public OrderView getOrder(String customerUsername, Long orderId) {
        Objects.requireNonNull(customerUsername, "customerUsername");
        return orderRepository.findDetailedByIdAndCustomerUsername(orderId, customerUsername)
                .map(OrderHistoryService::toView)
                .orElseThrow(() -> new OrderNotFoundException(orderId));
    }

    private static OrderView toView(CustomerOrder order) {
        List<OrderLineView> lines = order.getLines().stream()
                .map(OrderHistoryService::toView)
                .toList();
        return new OrderView(order.getId(), order.getPlacedAt(), order.getTotal(), lines);
    }

    private static OrderLineView toView(OrderLine line) {
        Product product = line.getProduct();
        return new OrderLineView(product.getId(), product.getName(),
                product.getShop().getId(), product.getShop().getName(),
                line.getQuantity(), line.getUnitPrice(), product.hasImage());
    }
}