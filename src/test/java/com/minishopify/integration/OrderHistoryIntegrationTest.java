package com.minishopify.integration;

import com.minishopify.model.Product;
import com.minishopify.model.Role;
import com.minishopify.model.Shop;
import com.minishopify.repository.CustomerOrderRepository;
import com.minishopify.repository.ProductRepository;
import com.minishopify.repository.ShopRepository;
import com.minishopify.service.UserAccountService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

/** Two real customers log in, one checks out, and each only sees their own orders. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:order-history-tests;DB_CLOSE_DELAY=-1")
class OrderHistoryIntegrationTest {

    @Value("${local.server.port}")
    private int port;
    @Autowired
    private ShopRepository shopRepository;
    @Autowired
    private ProductRepository productRepository;
    @Autowired
    private CustomerOrderRepository orderRepository;
    @Autowired
    private UserAccountService userAccountService;

    private Shop shop;
    private Product tarts;

    @BeforeEach
    void setUp() {
        orderRepository.deleteAll();
        productRepository.deleteAll();
        shopRepository.deleteAll();
        shop = shopRepository.save(new Shop("History Goods", null));
        tarts = productRepository.save(new Product(shop, "Butter tarts", null, new BigDecimal("12.50"), 10));
    }

    @Test
    void customerSeesTheirOrderInMyOrdersAndItsDetails() throws Exception {
        Browser alice = Browser.loggedInAs(Role.CUSTOMER, this);
        long orderId = alice.buy(tarts, 2);

        HttpResponse<String> list = alice.get("/orders");
        assertThat(list.statusCode()).isEqualTo(200);
        assertThat(list.body()).contains("My orders", "Order #" + orderId, "$25.00");

        HttpResponse<String> details = alice.get("/orders/" + orderId);
        assertThat(details.statusCode()).isEqualTo(200);
        assertThat(details.body()).contains("Order #" + orderId, "Butter tarts", "History Goods",
                "Total (2 items)", "$25.00");
    }

    @Test
    void anotherCustomerCantSeeTheOrder() throws Exception {
        Browser alice = Browser.loggedInAs(Role.CUSTOMER, this);
        long orderId = alice.buy(tarts, 1);
        Browser bob = Browser.loggedInAs(Role.CUSTOMER, this);

        assertThat(bob.get("/orders").body()).contains("You haven't placed any orders yet.")
                .doesNotContain("Order #" + orderId);
        assertThat(bob.get("/orders/" + orderId).statusCode()).isEqualTo(404);
        assertThat(bob.get("/checkout/confirmation/" + orderId).statusCode()).isEqualTo(404);
    }

    @Test
    void visitorsAreSentToLoginAndMerchantsAreForbidden() throws Exception {
        Browser visitor = new Browser(this, null);
        HttpResponse<String> response = visitor.get("/orders");
        assertThat(response.statusCode()).isEqualTo(302);
        assertThat(response.headers().firstValue("Location").orElseThrow()).contains("/login");

        Browser merchant = Browser.loggedInAs(Role.MERCHANT, this);
        assertThat(merchant.get("/orders").statusCode()).isEqualTo(403);
    }

    /** One HTTP client with its own cookies, like one person's browser. */
    private static final class Browser {

        private final OrderHistoryIntegrationTest test;
        private final HttpClient http = HttpClient.newBuilder()
                .cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL)).build();
        private String csrfToken;

        private Browser(OrderHistoryIntegrationTest test, String csrfToken) {
            this.test = test;
            this.csrfToken = csrfToken;
        }

        static Browser loggedInAs(Role role, OrderHistoryIntegrationTest test) throws Exception {
            Browser browser = new Browser(test, null);
            browser.csrfToken = WebLogin.logInAsNew(role, test.userAccountService, browser.http, test.port);
            return browser;
        }

        /** Adds the product to the cart, checks out, and returns the new order's id. */
        long buy(Product product, int quantity) throws Exception {
            HttpResponse<String> added = post("/cart/add", "productId=" + product.getId()
                    + "&quantity=" + quantity + "&shopId=" + test.shop.getId());
            assertThat(added.statusCode()).isEqualTo(302);

            HttpResponse<String> checkout = post("/checkout", "");
            assertThat(checkout.statusCode()).isEqualTo(302);
            // Tomcat may append ";jsessionid=..." to a redirect, so keep only the path.
            String location = URI.create(checkout.headers().firstValue("Location").orElseThrow())
                    .getPath().split(";", 2)[0];
            assertThat(location).startsWith("/checkout/confirmation/");
            return Long.parseLong(location.substring(location.lastIndexOf('/') + 1));
        }

        HttpResponse<String> get(String path) throws Exception {
            URI uri = URI.create("http://localhost:" + test.port + path);
            return http.send(HttpRequest.newBuilder(uri).build(), HttpResponse.BodyHandlers.ofString());
        }

        private HttpResponse<String> post(String path, String form) throws Exception {
            HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + test.port + path))
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .header(WebLogin.CSRF_HEADER, csrfToken)
                    .POST(HttpRequest.BodyPublishers.ofString(form)).build();
            return http.send(request, HttpResponse.BodyHandlers.ofString());
        }
    }
}