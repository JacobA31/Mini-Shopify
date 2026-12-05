package com.minishopify.service;

import com.minishopify.dto.OrderView;
import com.minishopify.dto.ShopDetails;
import com.minishopify.exception.NotShopOwnerException;
import com.minishopify.exception.ShopNotFoundException;
import com.minishopify.model.CustomerOrder;
import com.minishopify.model.OrderLine;
import com.minishopify.model.Product;
import com.minishopify.model.Shop;
import com.minishopify.model.Tag;
import com.minishopify.repository.CustomerOrderRepository;
import com.minishopify.repository.ShopRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MerchantDashboardServiceTest {

    @Mock
    private ShopRepository shopRepository;
    @Mock
    private CustomerOrderRepository orderRepository;
    @Mock
    private ShopService shopService;
    @InjectMocks
    private MerchantDashboardService service;

    @Test
    void listsTheMerchantsShopsAsViewsAndNormalizesTheUsername() {
        Shop shop = shop(1L, "Alice's shop");
        shop.addTag(new Tag("toys"));
        shop.addTag(new Tag("books"));
        when(shopRepository.findByOwner_UsernameOrderByNameAscIdAsc("alice")).thenReturn(List.of(shop));

        List<ShopDetails> shops = service.getShops("ALICE");

        assertThat(shops).extracting(ShopDetails::getId).containsExactly(1L);
        assertThat(shops.get(0).getName()).isEqualTo("Alice's shop");
        assertThat(shops.get(0).getTags()).containsExactly("books", "toys");
    }

    @Test
    void merchantWithNoShopsGetsAnEmptyList() {
        assertThat(service.getShops("alice")).isEmpty();
    }

    @Test
    void mixedShopOrderIncludesOnlyThisShopsLinesAndCheckoutPrices() {
        Shop ours = shop(1L, "Alice's shop");
        Shop theirs = shop(2L, "Bob's shop");
        Product tarts = new Product(ours, "Tarts", null, new BigDecimal("99.00"), 10);
        Product syrup = new Product(ours, "Syrup", null, new BigDecimal("9.99"), 10);
        Product book = new Product(theirs, "Private book", null, new BigDecimal("50.00"), 10);
        CustomerOrder order = new CustomerOrder(LocalDateTime.of(2026, 12, 5, 12, 0), "customer");
        order.addLine(new OrderLine(tarts, 2, new BigDecimal("12.50")));
        order.addLine(new OrderLine(syrup, 1, new BigDecimal("9.99")));
        order.addLine(new OrderLine(book, 1, new BigDecimal("50.00")));
        when(orderRepository.findOrdersForShop(1L)).thenReturn(List.of(order));

        OrderView view = service.getShopOrders(1L, "alice").get(0);

        assertThat(view.getPlacedAt()).isEqualTo(order.getPlacedAt());
        assertThat(view.getLines()).extracting(line -> line.getProductName()).containsExactly("Tarts", "Syrup");
        assertThat(view.getTotal()).isEqualByComparingTo("34.99");
        assertThat(view.getItemCount()).isEqualTo(3);
        assertThat(view.getLines().get(0).getUnitPrice()).isEqualByComparingTo("12.50");
        assertThat(order.getTotal()).isEqualByComparingTo("84.99");
        assertThat(order.getLines()).hasSize(3);
    }

    @Test
    void shopWithNoOrdersGetsAnEmptyList() {
        assertThat(service.getShopOrders(1L, "alice")).isEmpty();
    }

    @Test
    void anotherMerchantsShopIsRejectedBeforeOrdersAreQueried() {
        doThrow(new NotShopOwnerException(2L)).when(shopService).checkOwner(2L, "alice");

        assertThatThrownBy(() -> service.getShopOrders(2L, "alice")).isInstanceOf(NotShopOwnerException.class);
        verifyNoInteractions(orderRepository);
    }

    @Test
    void missingShopIsRejectedBeforeOrdersAreQueried() {
        doThrow(new ShopNotFoundException(99L)).when(shopService).checkOwner(99L, "alice");

        assertThatThrownBy(() -> service.getShopOrders(99L, "alice")).isInstanceOf(ShopNotFoundException.class);
        verifyNoInteractions(orderRepository);
    }

    private Shop shop(Long id, String name) {
        Shop shop = new Shop(name, null);
        ReflectionTestUtils.setField(shop, "id", id);
        return shop;
    }
}
