package com.minishopify.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.minishopify.model.CustomerOrder;

/** Database operations for completed customer orders. */
public interface CustomerOrderRepository extends JpaRepository<CustomerOrder, Long> {

    /** Find matching orders without filtering their fetched lines; the service builds the shop's view. */
    @EntityGraph(attributePaths = {"lines", "lines.product", "lines.product.shop"})
    @Query("""
            select o from CustomerOrder o
            where exists (select l.id from OrderLine l
                          where l.customerOrder = o and l.product.shop.id = :shopId)
            order by o.placedAt desc, o.id desc
            """)
    List<CustomerOrder> findOrdersForShop(@Param("shopId") Long shopId);

    @EntityGraph(attributePaths = {"lines", "lines.product"})
    Optional<CustomerOrder> findDetailedById(Long id);

    /** A customer's orders, newest first, with their lines, products and shops loaded. */
    @EntityGraph(attributePaths = {"lines", "lines.product", "lines.product.shop"})
    List<CustomerOrder> findByCustomerUsernameOrderByPlacedAtDescIdDesc(String customerUsername);

    /** One order, but only if this customer placed it. */
    @EntityGraph(attributePaths = {"lines", "lines.product", "lines.product.shop"})
    Optional<CustomerOrder> findDetailedByIdAndCustomerUsername(Long id, String customerUsername);

}
