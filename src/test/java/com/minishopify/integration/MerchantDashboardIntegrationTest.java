package com.minishopify.integration;

import com.minishopify.model.Product;
import com.minishopify.model.Role;
import com.minishopify.model.Shop;
import com.minishopify.model.UserAccount;
import com.minishopify.repository.CustomerOrderRepository;
import com.minishopify.repository.ProductRepository;
import com.minishopify.repository.ShopRepository;
import com.minishopify.repository.UserAccountRepository;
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

/** Real logins, checkout, merchant pages and database, isolated from other integration tests. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:merchant-dashboard-tests;DB_CLOSE_DELAY=-1")
class MerchantDashboardIntegrationTest {
    @Value("${local.server.port}")
    private int port;
    @Autowired
    private ShopRepository shops;
    @Autowired
    private ProductRepository products;
    @Autowired
    private CustomerOrderRepository orders;
    @Autowired
    private UserAccountRepository users;
    @Autowired
    private UserAccountService accounts;
    private UserAccount alice;
    private Shop bookShop;
    private Shop gadgetShop;
    private Product notebook;
    private Product gadget;

    @BeforeEach
    void setUp() {
        orders.deleteAll();
        products.deleteAll();
        shops.deleteAll();
        alice = merchant();
        bookShop = shops.save(new Shop("Dashboard Books", null, alice));
        gadgetShop = shops.save(new Shop("Private Gadgets", null, merchant()));
        notebook = products.save(new Product(bookShop, "Notebook", null, new BigDecimal("10.00"), 10));
        gadget = products.save(new Product(gadgetShop, "Gadget", null, new BigDecimal("20.00"), 10));
    }

    @Test
    void dashboardListsOnlyOwnedShopsAndEveryManagementLinkWorks() throws Exception {
        Shop first = shops.save(new Shop("Another shop", null, alice));
        HttpClient http = client(alice.getUsername());
        HttpResponse<String> page = get(http, "/merchant/shops");
        assertThat(page.statusCode()).isEqualTo(200);
        assertThat(page.body()).contains("Another shop", "Dashboard Books").doesNotContain("Private Gadgets");
        assertThat(page.body().indexOf("Another shop")).isLessThan(page.body().indexOf("Dashboard Books"));
        for (String suffix : new String[]{"", "/products", "/edit", "/orders"}) {
            String path = "/shops/" + bookShop.getId() + suffix;
            assertThat(page.body()).contains("href=\"" + path + "\"");
            assertThat(get(http, path).statusCode()).isEqualTo(200);
        }
        assertThat(page.body()).contains("href=\"/shops/" + first.getId() + "\"");
    }

    @Test
    void checkoutAcrossShopsShowsOnlyTheSelectedShopsItemsAndTotal() throws Exception {
        HttpClient customer = client(WebLogin.createAccount(accounts, Role.CUSTOMER));
        assertThat(post(customer, "/cart/add", "productId=" + notebook.getId() + "&quantity=2&shopId="
                + bookShop.getId()).statusCode()).isEqualTo(302);
        assertThat(post(customer, "/cart/add", "productId=" + gadget.getId() + "&quantity=1&shopId="
                + gadgetShop.getId()).statusCode()).isEqualTo(302);
        HttpResponse<String> checkout = post(customer, "/checkout", "");
        assertThat(checkout.statusCode()).isEqualTo(302);
        assertThat(checkout.headers().firstValue("Location").orElseThrow()).contains("/checkout/confirmation/");
        Long orderId = orders.findAll().get(0).getId();
        HttpResponse<String> page = get(client(alice.getUsername()), "/shops/" + bookShop.getId() + "/orders");
        assertThat(page.statusCode()).isEqualTo(200);
        assertThat(page.body()).contains("Order #" + orderId, "Notebook", "Shop total (2 items)", "$20.00")
                .doesNotContain("Gadget", "Private Gadgets", "$40.00");
        assertThat(orders.findById(orderId).orElseThrow().getTotal()).isEqualByComparingTo("40.00");
    }

    @Test
    void emptyDashboardAndShopOrdersHaveHelpfulMessages() throws Exception {
        HttpClient emptyMerchant = client(merchant().getUsername());
        assertThat(get(emptyMerchant, "/merchant/shops").body()).contains("You haven't created any shops yet.");
        assertThat(get(client(alice.getUsername()), "/shops/" + bookShop.getId() + "/orders").body())
                .contains("No orders have been placed in this shop yet.");
    }

    @Test
    void anotherOwnersOrdersAreForbiddenAndMissingShopReturns404() throws Exception {
        HttpClient http = client(alice.getUsername());
        assertThat(get(http, "/shops/" + gadgetShop.getId() + "/orders").statusCode()).isEqualTo(403);
        assertThat(get(http, "/shops/9223372036854775807/orders").statusCode()).isEqualTo(404);
    }

    @Test
    void visitorMustLogInAndCustomerCannotOpenMerchantPages() throws Exception {
        HttpClient visitor = client(null);
        HttpClient customer = client(WebLogin.createAccount(accounts, Role.CUSTOMER));
        for (String path : new String[]{"/merchant/shops", "/shops/" + bookShop.getId() + "/orders"}) {
            HttpResponse<String> response = get(visitor, path);
            assertThat(response.statusCode()).isEqualTo(302);
            assertThat(response.headers().firstValue("Location").orElseThrow()).contains("/login");
            assertThat(get(customer, path).statusCode()).isEqualTo(403);
        }
    }

    private UserAccount merchant() {
        return users.findByUsername(WebLogin.createAccount(accounts, Role.MERCHANT)).orElseThrow();
    }

    private HttpClient client(String username) throws Exception {
        HttpClient http = HttpClient.newBuilder().cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL)).build();
        if (username != null) {
            assertThat(WebLogin.logIn(username, WebLogin.PASSWORD, http, port).statusCode()).isEqualTo(302);
        }
        return http;
    }

    private HttpResponse<String> get(HttpClient http, String path) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(HttpClient http, String path, String form) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .header(WebLogin.CSRF_HEADER, WebLogin.csrfToken(http, port))
                .POST(HttpRequest.BodyPublishers.ofString(form)).build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
