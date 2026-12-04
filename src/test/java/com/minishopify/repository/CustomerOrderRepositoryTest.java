package com.minishopify.repository;

import com.minishopify.model.CustomerOrder;
import com.minishopify.model.OrderLine;
import com.minishopify.model.Product;
import com.minishopify.model.Shop;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/** Runs against H2 with the Flyway migrations, so it also checks the customer_username column. */
@DataJpaTest
class CustomerOrderRepositoryTest {

    @Autowired
    private CustomerOrderRepository orderRepository;
    @Autowired
    private ShopRepository shopRepository;
    @Autowired
    private ProductRepository productRepository;
    @Autowired
    private EntityManager entityManager;

    private Product tarts;
    private Product syrup;
    private CustomerOrder aliceOld;
    private CustomerOrder aliceNew;
    private CustomerOrder bobs;

    @BeforeEach
    void setUp() {
        Shop shop = shopRepository.save(new Shop("Maple Goods", "Canadian treats"));
        tarts = productRepository.save(new Product(shop, "Butter tarts", null, new BigDecimal("12.50"), 10));
        syrup = productRepository.save(new Product(shop, "Maple syrup", null, new BigDecimal("9.99"), 10));

        aliceOld = order("alice", LocalDateTime.of(2026, 11, 20, 10, 0), tarts, 1);
        aliceNew = order("alice", LocalDateTime.of(2026, 11, 27, 15, 30), syrup, 2);
        bobs = order("bob", LocalDateTime.of(2026, 11, 25, 9, 0), tarts, 3);
        order(null, LocalDateTime.of(2026, 11, 26, 9, 0), syrup, 1);

        entityManager.flush();
        entityManager.clear();
    }

    @Test
    void findsOnlyThatCustomersOrdersNewestFirst() {
        List<CustomerOrder> orders = orderRepository.findByCustomerUsernameOrderByPlacedAtDescIdDesc("alice");

        assertThat(orders).extracting(CustomerOrder::getId)
                .containsExactly(aliceNew.getId(), aliceOld.getId());
    }

    @Test
    void loadsLinesProductsAndShopsWithTheOrders() {
        List<CustomerOrder> orders = orderRepository.findByCustomerUsernameOrderByPlacedAtDescIdDesc("alice");
        // Detach everything: lazy fields that weren't fetched would now throw.
        entityManager.clear();

        OrderLine line = orders.get(0).getLines().get(0);
        assertThat(line.getProduct().getName()).isEqualTo("Maple syrup");
        assertThat(line.getProduct().getShop().getName()).isEqualTo("Maple Goods");
        assertThat(orders.get(0).getTotal()).isEqualByComparingTo("19.98");
        assertThat(orders.get(0).getCustomerUsername()).isEqualTo("alice");
    }

    @Test
    void customerWithNoOrdersGetsAnEmptyList() {
        assertThat(orderRepository.findByCustomerUsernameOrderByPlacedAtDescIdDesc("carol")).isEmpty();
    }

    @Test
    void findsAnOrderOnlyForTheCustomerWhoPlacedIt() {
        assertThat(orderRepository.findDetailedByIdAndCustomerUsername(bobs.getId(), "bob")).isPresent();

        Optional<CustomerOrder> someoneElses = orderRepository.findDetailedByIdAndCustomerUsername(bobs.getId(), "alice");
        assertThat(someoneElses).isEmpty();
    }

    @Test
    void blankUsernameIsStoredAsNull() {
        CustomerOrder order = new CustomerOrder(LocalDateTime.now(), "  ");

        assertThat(order.getCustomerUsername()).isNull();
    }

    private CustomerOrder order(String username, LocalDateTime placedAt, Product product, int quantity) {
        CustomerOrder order = new CustomerOrder(placedAt, username);
        order.addLine(new OrderLine(product, quantity, product.getPrice()));
        return orderRepository.save(order);
    }
}