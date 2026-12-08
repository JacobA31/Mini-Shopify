package com.minishopify.integration;

import com.minishopify.model.Product;
import com.minishopify.model.Role;
import com.minishopify.model.Shop;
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
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Login, registration, and who may open which page (#33), through real HTTP requests with a
 * session cookie, the real login form, CSRF tokens, and the database.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class SecurityIntegrationTest {

    @Value("${local.server.port}")
    private int port;

    @Autowired
    private UserAccountService userAccountService;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private ShopRepository shopRepository;

    @Autowired
    private ProductRepository productRepository;

    /** A new client per test: a new cookie jar, so a new session. */
    private HttpClient http;
    private Shop shop;
    private Product tarts;
    /** The merchant who owns {@link #shop} only they can open its merchant pages. */
    private String ownerUsername;

    @BeforeEach
    void setUp() {
        http = HttpClient.newBuilder()
                .cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL))
                .build();
        ownerUsername = WebLogin.createAccount(userAccountService, Role.MERCHANT);
        shop = shopRepository.save(new Shop("Security Test Shop " + UUID.randomUUID(), null,
                userAccountRepository.findByUsername(ownerUsername).orElseThrow()));
        tarts = productRepository.save(new Product(shop, "Butter tarts", null, new BigDecimal("12.50"), 5));
    }

    private List<String> merchantPages() {
        String shopPath = "/shops/" + shop.getId();
        return List.of("/shops/new", shopPath, shopPath + "/edit", shopPath + "/products",
                shopPath + "/products/new", shopPath + "/products/" + tarts.getId() + "/edit");
    }

    @Test
    void visitorRegistersThenLogsInAndSeesTheirNameInTheNav() throws Exception {
        String username = "New.User-" + UUID.randomUUID().toString().substring(0, 8);
        String body = "username=" + username + "&password=s3cret-pass&confirmPassword=s3cret-pass&role=CUSTOMER";

        HttpResponse<String> registered = post("/register", body, WebLogin.csrfToken(http, port));
        assertThat(registered.statusCode()).isEqualTo(302);
        assertThat(redirectPath(registered)).isEqualTo("/login");
        assertThat(get("/login").body()).contains("Account created");

        HttpResponse<String> loggedIn = WebLogin.logIn(username, "s3cret-pass", http, port);
        assertThat(loggedIn.statusCode()).isEqualTo(302);
        assertThat(redirectPath(loggedIn)).isEqualTo("/");
        assertThat(get("/").body()).contains(username.toLowerCase(), "Log out").doesNotContain(">Register</a>");
    }

    @Test
    void passwordsAreStoredAsBcryptHashes() {
        String username = WebLogin.createAccount(userAccountService, Role.CUSTOMER);

        String hash = userAccountRepository.findByUsername(username).orElseThrow().getPasswordHash();

        assertThat(hash).startsWith("$2a$").doesNotContain(WebLogin.PASSWORD);
    }

    @Test
    void wrongPasswordShowsAnErrorAndDoesNotLogIn() throws Exception {
        String username = WebLogin.createAccount(userAccountService, Role.MERCHANT);

        HttpResponse<String> response = WebLogin.logIn(username, "not-the-password", http, port);

        assertThat(response.headers().firstValue("Location").orElseThrow()).endsWith("/login?error");
        assertThat(get("/login?error").body()).contains("Wrong username or password.");
        assertThat(redirectPath(get("/shops/new"))).isEqualTo("/login");
    }

    @Test
    void visitorsCanBrowseSearchViewCatalogsAndUseTheCart() throws Exception {
        for (String path : List.of("/", "/?query=security", "/shops/" + shop.getId() + "/catalog", "/cart",
                "/login", "/register")) {
            assertThat(get(path).statusCode()).as(path).isEqualTo(200);
        }
        HttpResponse<String> health = http.send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/actuator/health")).build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(health.statusCode()).isEqualTo(200);
        assertThat(get("/").body()).contains("Log in", "Register", "Create a shop", "Cart");
    }

    // tarts has no picture, so the catalog shows the placeholder, which visitors must be able to load
    @Test
    void visitorsCanLoadThePlaceholderPicture() throws Exception {
        assertThat(get("/shops/" + shop.getId() + "/catalog").body()).contains("/images/placeholder.svg");

        HttpResponse<String> placeholder = get("/images/placeholder.svg");

        assertThat(placeholder.statusCode()).isEqualTo(200);
        assertThat(placeholder.headers().firstValue("Content-Type")).hasValueSatisfying(
                type -> assertThat(type).startsWith("image/svg+xml"));
    }

    // Before /images/** was public, the placeholder request was saved as the page to return to,
    // so a visitor who then logged in landed on the SVG file
    @Test
    void visitorWhoBrowsedACatalogLogsInWithoutLandingOnThePlaceholder() throws Exception {
        get("/shops/" + shop.getId() + "/catalog");
        get("/images/placeholder.svg");

        HttpResponse<String> login = WebLogin.logIn(ownerUsername, WebLogin.PASSWORD, http, port);

        assertThat(redirectPath(login)).isEqualTo("/");
    }

    @Test
    void merchantPagesSendVisitorsToTheLoginPage() throws Exception {
        for (String path : merchantPages()) {
            HttpResponse<String> response = get(path);
            assertThat(response.statusCode()).as(path).isEqualTo(302);
            assertThat(redirectPath(response)).as(path).isEqualTo("/login");
        }
    }

    @Test
    void merchantPagesAreForbiddenForCustomers() throws Exception {
        WebLogin.logInAsNew(Role.CUSTOMER, userAccountService, http, port);

        for (String path : merchantPages()) {
            HttpResponse<String> response = get(path);
            assertThat(response.statusCode()).as(path).isEqualTo(403);
            assertThat(response.body()).as(path).contains("Access denied");
        }
        assertThat(get("/").body()).doesNotContain("Create a shop");
    }

    @Test
    void merchantsCannotOpenAnotherMerchantsShopPages() throws Exception {
        WebLogin.logInAsNew(Role.MERCHANT, userAccountService, http, port);

        for (String path : merchantPages()) {
            if (!path.equals("/shops/new")) {
                assertThat(get(path).statusCode()).as(path).isEqualTo(403);
            }
        }
        assertThat(get("/shops/new").statusCode()).isEqualTo(200);
    }

    @Test
    void merchantsCanOpenMerchantPagesButNotCheckOut() throws Exception {
        WebLogin.logIn(ownerUsername, WebLogin.PASSWORD, http, port);
        String csrfToken = WebLogin.csrfToken(http, port);

        for (String path : merchantPages()) {
            assertThat(get(path).statusCode()).as(path).isEqualTo(200);
        }
        assertThat(post("/checkout", "", csrfToken).statusCode()).isEqualTo(403);
    }

    @Test
    void visitorWhoClicksCheckoutLogsInAndComesBackToTheSameCart() throws Exception {
        String username = WebLogin.createAccount(userAccountService, Role.CUSTOMER);
        post("/cart/add", "productId=" + tarts.getId() + "&quantity=2&shopId=" + shop.getId(),
                WebLogin.csrfToken(http, port));
        assertThat(get("/cart").body()).contains("Butter tarts", "action=\"/checkout\" method=\"get\"");

        // A visitor's Checkout button is a GET /checkout, which needs a customer
        assertThat(redirectPath(get("/checkout"))).isEqualTo("/login");

        HttpResponse<String> loggedIn = WebLogin.logIn(username, WebLogin.PASSWORD, http, port);
        assertThat(redirectPath(loggedIn)).isEqualTo("/checkout");
        HttpResponse<String> backToCart = get(loggedIn.headers().firstValue("Location").orElseThrow());
        assertThat(redirectPath(backToCart)).isEqualTo("/cart");

        String cart = get("/cart").body();
        assertThat(cart).contains("Butter tarts", "Total (2 items)", "action=\"/checkout\" method=\"post\"");
    }

    @Test
    void visitorsCannotPostACheckout() throws Exception {
        HttpResponse<String> response = post("/checkout", "", WebLogin.csrfToken(http, port));

        assertThat(response.statusCode()).isEqualTo(302);
        assertThat(redirectPath(response)).isEqualTo("/login");
    }

    @Test
    void logOutEndsTheSession() throws Exception {
        String csrfToken = WebLogin.logInAsNew(Role.MERCHANT, userAccountService, http, port);
        assertThat(get("/shops/new").statusCode()).isEqualTo(200);

        HttpResponse<String> loggedOut = post("/logout", "", csrfToken);

        assertThat(loggedOut.headers().firstValue("Location").orElseThrow()).endsWith("/login?logout");
        assertThat(get("/login?logout").body()).contains("You have been logged out.");
        assertThat(redirectPath(get("/shops/new"))).isEqualTo("/login");
    }

    @Test
    void formsWithoutTheCsrfTokenAreRejected() throws Exception {
        WebLogin.logInAsNew(Role.MERCHANT, userAccountService, http, port);
        long shopsBefore = shopRepository.count();

        HttpResponse<String> response = post("/shops", "name=Forged+Shop", null);

        assertThat(response.statusCode()).isEqualTo(403);
        assertThat(shopRepository.count()).isEqualTo(shopsBefore);
    }

    private HttpResponse<String> get(String pathOrUrl) throws Exception {
        URI uri = URI.create("http://localhost:" + port).resolve(pathOrUrl);
        return http.send(HttpRequest.newBuilder(uri).header("Accept", "text/html").build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String path, String form, String csrfToken) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Accept", "text/html")
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form));
        if (csrfToken != null) {
            request.header(WebLogin.CSRF_HEADER, csrfToken);
        }
        return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static String redirectPath(HttpResponse<String> response) {
        assertThat(response.statusCode()).isEqualTo(302);
        // Tomcat may send an absolute redirect and append a session id before cookies are established
        return URI.create(response.headers().firstValue("Location").orElseThrow()).getPath().split(";", 2)[0];
    }
}
