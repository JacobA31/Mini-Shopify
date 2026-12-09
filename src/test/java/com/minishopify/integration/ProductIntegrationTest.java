package com.minishopify.integration;

import com.minishopify.model.Product;
import com.minishopify.model.Role;
import com.minishopify.model.Shop;
import com.minishopify.model.UserAccount;
import com.minishopify.repository.ProductRepository;
import com.minishopify.repository.ShopRepository;
import com.minishopify.repository.UserAccountRepository;
import com.minishopify.service.UserAccountService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import java.io.ByteArrayOutputStream;
import java.util.Map;

/**
 * Integration tests for adding products to a shop: exercise the real HTTP routes, rendered pages,
 * service logic, and database.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ProductIntegrationTest {

    @Value("${local.server.port}")
    private int port;

    @Autowired
    private ShopRepository shopRepository;

    @Autowired
    private ProductRepository productRepository;

    private final HttpClient http = HttpClient.newBuilder()
        .cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL))
        .build();

    @Autowired
    private UserAccountService userAccountService;

    @Autowired
    private UserAccountRepository userAccountRepository;

    private String csrfToken;
    private UserAccount merchant;

    // The product pages need a logged-in merchant who also owns the shops this test creates
    @BeforeEach
    void logInAsMerchant() throws Exception {
        String username = WebLogin.createAccount(userAccountService, Role.MERCHANT);
        WebLogin.logIn(username, WebLogin.PASSWORD, http, port);
        csrfToken = WebLogin.csrfToken(http, port);
        merchant = userAccountRepository.findByUsername(username).orElseThrow();
    }

    private HttpResponse<String> getPage(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
            .header("Accept", "text/html")
            .build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> postForm(String path, String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
            .header("Accept", "text/html")
            .header("Content-Type", "application/x-www-form-urlencoded")
            .header(WebLogin.CSRF_HEADER, csrfToken)
            .POST(HttpRequest.BodyPublishers.ofString(body))
            .build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<byte[]> getBytes(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
            .build();
        return http.send(request, HttpResponse.BodyHandlers.ofByteArray());
    }

    private HttpResponse<String> postMultipart(String path, Map<String, String> fields,
                                               String fileField, String fileName,
                                               String fileType, byte[] fileBytes) throws Exception {
        String boundary = "----ProductTest" + UUID.randomUUID();
        ByteArrayOutputStream body = new ByteArrayOutputStream();

        for (Map.Entry<String, String> field : fields.entrySet()) {
            body.write(("--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"" + field.getKey() + "\"\r\n\r\n"
                + field.getValue() + "\r\n").getBytes(StandardCharsets.UTF_8));
        }

        body.write(("--" + boundary + "\r\n"
            + "Content-Disposition: form-data; name=\"" + fileField + "\"; filename=\"" + fileName + "\"\r\n"
            + "Content-Type: " + fileType + "\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        body.write(fileBytes);
        body.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));

        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
            .header("Accept", "text/html")
            .header("Content-Type", "multipart/form-data; boundary=" + boundary)
            .header(WebLogin.CSRF_HEADER, csrfToken)
            .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray()))
            .build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private String formValue(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    // A shop for the products to belong to
    private Shop createShop() {
        return shopRepository.save(new Shop("Product Test Shop " + UUID.randomUUID(), "A shop for product tests", merchant));
    }

    private String productForm(String name, String price, String inventory) {
        return "name=" + formValue(name)
            + "&description=" + formValue("Fresh beans")
            + "&price=" + formValue(price)
            + "&inventory=" + formValue(inventory);
    }

    @Test
    void addingProductPersistsItAndShowsItOnTheProductList() throws Exception {
        Shop shop = createShop();
        String productName = "Dark Roast " + UUID.randomUUID();

        HttpResponse<String> submission = postForm(
            "/shops/" + shop.getId() + "/products",
            productForm("  " + productName + "  ", "12.50", "5"));

        assertThat(submission.statusCode()).isBetween(300, 399);
        assertThat(URI.create(submission.headers().firstValue("Location").orElseThrow()).getPath())
            .startsWith("/shops/" + shop.getId() + "/products");

        HttpResponse<String> list = getPage("/shops/" + shop.getId() + "/products");
        assertThat(list.statusCode()).isEqualTo(200);
        assertThat(list.body())
            .contains(shop.getName())
            .contains(productName)
            .contains("Fresh beans");

        List<Product> savedProducts = productRepository.findByShopId(shop.getId());
        assertThat(savedProducts).hasSize(1);
        assertThat(savedProducts.get(0).getName()).isEqualTo(productName);
        assertThat(savedProducts.get(0).getDescription()).isEqualTo("Fresh beans");
        assertThat(savedProducts.get(0).getPrice()).isEqualByComparingTo("12.50");
        assertThat(savedProducts.get(0).getInventory()).isEqualTo(5);
    }

    @Test
    void invalidProductIsRejectedWithoutSaving() throws Exception {
        Shop shop = createShop();

        HttpResponse<String> response = postForm(
            "/shops/" + shop.getId() + "/products",
            productForm("   ", "12.50", "-1"));

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("Name is required");
        assertThat(productRepository.findByShopId(shop.getId())).isEmpty();
    }

    // The column is varchar(255): a longer description must be a form error, not a database error (500)
    @Test
    void descriptionLongerThanTheColumnIsRejectedWithoutSaving() throws Exception {
        Shop shop = createShop();
        String path = "/shops/" + shop.getId() + "/products";

        HttpResponse<String> tooLong = postForm(path, "name=Long+one&description=" + "x".repeat(256)
            + "&price=1.00&inventory=1");

        assertThat(tooLong.statusCode()).isEqualTo(200);
        assertThat(tooLong.body()).contains("Description must be at most 255 characters");
        assertThat(productRepository.findByShopId(shop.getId())).isEmpty();

        HttpResponse<String> longest = postForm(path, "name=Longest+allowed&description=" + "x".repeat(255)
            + "&price=1.00&inventory=1");

        assertThat(longest.statusCode()).isBetween(300, 399);
        assertThat(productRepository.findByShopId(shop.getId()))
            .extracting(Product::getDescription)
            .containsExactly("x".repeat(255));
    }

    @Test
    void productOnlyAppearsInItsOwnShop() throws Exception {
        Shop shop = createShop();
        Shop otherShop = createShop();
        String productName = "Dark Roast " + UUID.randomUUID();

        HttpResponse<String> submission = postForm(
            "/shops/" + shop.getId() + "/products",
            productForm(productName, "12.50", "5"));

        assertThat(submission.statusCode()).isBetween(300, 399);

        HttpResponse<String> otherList = getPage("/shops/" + otherShop.getId() + "/products");
        assertThat(otherList.statusCode()).isEqualTo(200);
        assertThat(otherList.body()).doesNotContain(productName);
        assertThat(productRepository.findByShopId(otherShop.getId())).isEmpty();
    }

    @Test
    void unknownShopReturnsNotFound() throws Exception {
        assertThat(getPage("/shops/999999999/products").statusCode()).isEqualTo(404);
        assertThat(getPage("/shops/999999999/products/new").statusCode()).isEqualTo(404);
        assertThat(postForm("/shops/999999999/products", productForm("Dark Roast", "12.50", "5")).statusCode())
            .isEqualTo(404);
    }

    @Test
    void uploadedImageIsStoredAndServedBackWithItsContentType() throws Exception {
        Shop shop = createShop();
        String productName = "Dark Roast " + UUID.randomUUID();
        byte[] image = new byte[1000];
        for (int i = 0; i < image.length; i++) {
            image[i] = (byte) i;
        }

        HttpResponse<String> submission = postMultipart(
            "/shops/" + shop.getId() + "/products",
            Map.of("name", productName, "description", "Fresh beans", "price", "12.50", "inventory", "5"),
            "image", "beans.png", "image/png", image);

        assertThat(submission.statusCode()).isBetween(300, 399);

        List<Product> savedProducts = productRepository.findByShopId(shop.getId());
        assertThat(savedProducts).hasSize(1);
        Long productId = savedProducts.get(0).getId();
        String imagePath = "/shops/" + shop.getId() + "/products/" + productId + "/image";

        HttpResponse<byte[]> served = getBytes(imagePath);
        assertThat(served.statusCode()).isEqualTo(200);
        assertThat(served.headers().firstValue("Content-Type")).contains("image/png");
        assertThat(served.body()).isEqualTo(image);

        HttpResponse<byte[]> servedById = getBytes("/products/" + productId + "/image");
        assertThat(servedById.statusCode()).isEqualTo(200);
        assertThat(servedById.body()).isEqualTo(image);

        assertThat(getPage("/shops/" + shop.getId() + "/products").body())
            .contains("/products/" + productId + "/image");
    }
}
