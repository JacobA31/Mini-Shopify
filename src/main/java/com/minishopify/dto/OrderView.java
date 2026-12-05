package com.minishopify.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/** Read-only order view; merchant pages include only one shop's lines and subtotal. */
public final class OrderView {

    private final Long id;
    private final LocalDateTime placedAt;
    private final BigDecimal total;
    private final List<OrderLineView> lines;

    public OrderView(Long id, LocalDateTime placedAt, BigDecimal total, List<OrderLineView> lines) {
        this.id = id;
        this.placedAt = Objects.requireNonNull(placedAt, "placedAt");
        this.total = Objects.requireNonNull(total, "total");
        this.lines = List.copyOf(lines);
    }

    public Long getId() {
        return id;
    }

    public LocalDateTime getPlacedAt() {
        return placedAt;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public List<OrderLineView> getLines() {
        return lines;
    }

    /** Number of items in the order, counting quantities (2 tarts + 1 syrup = 3). */
    public int getItemCount() {
        return lines.stream().mapToInt(OrderLineView::getQuantity).sum();
    }
}
