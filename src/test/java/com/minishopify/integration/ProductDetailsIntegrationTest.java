package com.minishopify.integration;

import com.minishopify.model.Product;
import com.minishopify.model.Shop;
import com.minishopify.repository.ProductRepository;
import com.minishopify.repository.ShopRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for the product details page: exercise the real route, rendered page and database.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ProductDetailsIntegrationTest {

    @Value("${local.server.port}")
    private int port;

    @Autowired
    private ShopRepository shopRepository;

    @Autowired
    private ProductRepository productRepository;

    private final HttpClient http = HttpClient.newHttpClient();

    private HttpResponse<String> getPage(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
            .header("Accept", "text/html")
            .build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private Shop createShop() {
        return shopRepository.save(new Shop("Details Test Shop " + UUID.randomUUID(), "A shop for details tests"));
    }

    private Product createProduct(Shop shop, int inventory, boolean withPicture) {
        Product product = new Product(shop, "Dark Roast " + UUID.randomUUID(), "Fresh beans",
            new BigDecimal("12.50"), inventory);
        if (withPicture) {
            product.setImage(new byte[] {1, 2, 3}, "image/png");
        }
        return productRepository.save(product);
    }

    @Test
    void detailsPageShowsTheProductItsPictureAndAnAddToCartForm() throws Exception {
        Shop shop = createShop();
        Product product = createProduct(shop, 5, true);

        HttpResponse<String> page = getPage("/products/" + product.getId());

        assertThat(page.statusCode()).isEqualTo(200);
        assertThat(page.body())
            .contains(product.getName())
            .contains("Fresh beans")
            .contains("$12.50")
            .contains("5 in stock")
            .contains(shop.getName())
            .contains("/shops/" + shop.getId() + "/catalog")
            .contains("/products/" + product.getId() + "/image")
            .contains("/cart/add");
    }

    @Test
    void productWithoutPictureShowsThePlaceholder() throws Exception {
        Product product = createProduct(createShop(), 5, false);

        HttpResponse<String> page = getPage("/products/" + product.getId());

        assertThat(page.statusCode()).isEqualTo(200);
        assertThat(page.body())
            .contains("/images/placeholder.svg")
            .doesNotContain("/products/" + product.getId() + "/image");
    }

    @Test
    void outOfStockProductHasNoAddToCartForm() throws Exception {
        Product product = createProduct(createShop(), 0, true);

        HttpResponse<String> page = getPage("/products/" + product.getId());

        assertThat(page.statusCode()).isEqualTo(200);
        assertThat(page.body()).contains("Out of stock").doesNotContain("/cart/add");
    }

    @Test
    void unknownProductShowsTheNotFoundPage() throws Exception {
        HttpResponse<String> page = getPage("/products/999999999");

        assertThat(page.statusCode()).isEqualTo(404);
        assertThat(page.body()).contains("Page not found");
    }

}
