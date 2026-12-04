package com.minishopify.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import static org.mockito.Mockito.when;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.minishopify.dto.OrderLineView;
import com.minishopify.dto.OrderView;
import com.minishopify.exception.OrderNotFoundException;
import com.minishopify.model.CustomerOrder;
import com.minishopify.model.OrderLine;
import com.minishopify.model.Product;
import com.minishopify.model.Shop;
import com.minishopify.repository.CustomerOrderRepository;

/** Unit test: the repository is mocked, so no Spring context or database is started. */
@ExtendWith(MockitoExtension.class)
class OrderHistoryServiceTest {

    @Mock
    private CustomerOrderRepository orderRepository;

    @InjectMocks
    private OrderHistoryService service;

    @Test
    void mapsEachOrderAndItsLinesToViews() {
        CustomerOrder newer = order(8L, LocalDateTime.of(2026, 11, 27, 15, 30));
        CustomerOrder older = order(3L, LocalDateTime.of(2026, 11, 20, 10, 0));
        when(orderRepository.findByCustomerUsernameOrderByPlacedAtDescIdDesc("alice"))
                .thenReturn(List.of(newer, older));

        List<OrderView> orders = service.getOrders("alice");

        assertThat(orders).extracting(OrderView::getId).containsExactly(8L, 3L);
        OrderView first = orders.get(0);
        assertThat(first.getPlacedAt()).isEqualTo(LocalDateTime.of(2026, 11, 27, 15, 30));
        assertThat(first.getTotal()).isEqualByComparingTo("34.99");
        assertThat(first.getItemCount()).isEqualTo(3);

        OrderLineView tarts = first.getLines().get(0);
        assertThat(tarts.getProductName()).isEqualTo("Butter tarts");
        assertThat(tarts.getShopName()).isEqualTo("Maple Goods");
        assertThat(tarts.getQuantity()).isEqualTo(2);
        assertThat(tarts.getUnitPrice()).isEqualByComparingTo("12.50");
        assertThat(tarts.getLineTotal()).isEqualByComparingTo("25.00");
        assertThat(tarts.hasImage()).isFalse();
    }

    @Test
    void customerWithNoOrdersGetsAnEmptyList() {
        assertThat(service.getOrders("carol")).isEmpty();
    }

    @Test
    void getOrderReturnsTheCustomersOwnOrder() {
        when(orderRepository.findDetailedByIdAndCustomerUsername(8L, "alice"))
                .thenReturn(Optional.of(order(8L, LocalDateTime.now())));

        assertThat(service.getOrder("alice", 8L).getId()).isEqualTo(8L);
    }

    @Test
    void someoneElsesOrderIsNotFound() {
        // The repository finds nothing because the order belongs to another customer.
        when(orderRepository.findDetailedByIdAndCustomerUsername(8L, "bob"))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getOrder("bob", 8L))
                .isInstanceOf(OrderNotFoundException.class);
    }

    private CustomerOrder order(Long id, LocalDateTime placedAt) {
        Shop shop = new Shop("Maple Goods", null);
        ReflectionTestUtils.setField(shop, "id", 1L);
        CustomerOrder order = new CustomerOrder(placedAt, "alice");
        ReflectionTestUtils.setField(order, "id", id);
        order.addLine(new OrderLine(product(shop, 10L, "Butter tarts", "12.50"), 2, new BigDecimal("12.50")));
        order.addLine(new OrderLine(product(shop, 11L, "Maple syrup", "9.99"), 1, new BigDecimal("9.99")));
        return order;
    }

    private Product product(Shop shop, Long id, String name, String price) {
        Product product = new Product(shop, name, null, new BigDecimal(price), 5);
        ReflectionTestUtils.setField(product, "id", id);
        return product;
    }
}