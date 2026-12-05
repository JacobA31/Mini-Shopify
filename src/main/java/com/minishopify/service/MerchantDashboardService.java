package com.minishopify.service;

import com.minishopify.dto.OrderLineView;
import com.minishopify.dto.OrderView;
import com.minishopify.dto.ShopDetails;
import com.minishopify.model.CustomerOrder;
import com.minishopify.model.OrderLine;
import com.minishopify.model.Product;
import com.minishopify.model.Tag;
import com.minishopify.repository.CustomerOrderRepository;
import com.minishopify.repository.ShopRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/** Read-only merchant pages: owned shops and only the selected shop's part of each order. */
@Service
public class MerchantDashboardService {

    private final ShopRepository shopRepository;
    private final CustomerOrderRepository orderRepository;
    private final ShopService shopService;

    public MerchantDashboardService(ShopRepository shopRepository, CustomerOrderRepository orderRepository,
                                    ShopService shopService) {
        this.shopRepository = shopRepository;
        this.orderRepository = orderRepository;
        this.shopService = shopService;
    }

    @Transactional(readOnly = true)
    public List<ShopDetails> getShops(String merchantUsername) {
        String username = Objects.requireNonNull(merchantUsername, "merchantUsername").toLowerCase(Locale.ROOT);
        return shopRepository.findByOwner_UsernameOrderByNameAscIdAsc(username).stream()
                .map(shop -> new ShopDetails(shop.getId(), shop.getName(), shop.getDescription(),
                        shop.getTags().stream().map(Tag::getName).sorted().toList()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<OrderView> getShopOrders(Long shopId, String merchantUsername) {
        shopService.checkOwner(shopId, merchantUsername);
        return orderRepository.findOrdersForShop(shopId).stream()
                .map(order -> toShopOrder(order, shopId))
                .toList();
    }

    private static OrderView toShopOrder(CustomerOrder order, Long shopId) {
        List<OrderLineView> lines = order.getLines().stream()
                .filter(line -> shopId.equals(line.getProduct().getShop().getId()))
                .map(MerchantDashboardService::toLineView)
                .toList();
        BigDecimal shopTotal = lines.stream().map(OrderLineView::getLineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new OrderView(order.getId(), order.getPlacedAt(), shopTotal, lines);
    }

    private static OrderLineView toLineView(OrderLine line) {
        Product product = line.getProduct();
        return new OrderLineView(product.getId(), product.getName(),
                product.getShop().getId(), product.getShop().getName(),
                line.getQuantity(), line.getUnitPrice(), product.hasImage());
    }
}
