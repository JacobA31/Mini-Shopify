package com.minishopify.integration;

import com.minishopify.dto.ShopForm;
import com.minishopify.model.Role;
import com.minishopify.model.Shop;
import com.minishopify.repository.ShopRepository;
import com.minishopify.service.ShopService;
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

/**
 * Integration tests for a merchant editing a shop (#24): exercise the real HTTP routes, rendered pages,
 * service logic, and database.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class EditShopIntegrationTest {

    @Value("${local.server.port}")
    private int port;

    @Autowired
    private ShopService shopService;

    @Autowired
    private ShopRepository shopRepository;

    private final HttpClient http = HttpClient.newBuilder()
        .cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL))
        .build();

    @Autowired
    private UserAccountService userAccountService;

    private String csrfToken;
    private String merchantUsername;

    // The merchant pages need a logged-in merchant who also owns the shops this test creates
    @BeforeEach
    void logInAsMerchant() throws Exception {
        merchantUsername = WebLogin.createAccount(userAccountService, Role.MERCHANT);
        WebLogin.logIn(merchantUsername, WebLogin.PASSWORD, http, port);
        csrfToken = WebLogin.csrfToken(http, port);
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

    private String formValue(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private Shop createShop(String... tags) {
        ShopForm form = new ShopForm();
        form.setName("Edit Test Shop " + UUID.randomUUID());
        form.setDescription("Before editing");
        form.setTags(List.of(tags));
        return shopService.createShop(form, merchantUsername);
    }

    private List<Long> idsOfShopsTagged(String tag) {
        return shopRepository.findByTags_NameIgnoreCase(tag).stream().map(Shop::getId).toList();
    }

    @Test
    void editingShopSavesNewDetailsAndReplacesTags() throws Exception {
        String oldTag = "old-" + UUID.randomUUID();
        String keptTag = "kept-" + UUID.randomUUID();
        String newTag = "new-" + UUID.randomUUID();
        Shop shop = createShop(oldTag, keptTag);
        String newName = "Renamed Shop " + UUID.randomUUID();

        HttpResponse<String> editForm = getPage("/shops/" + shop.getId() + "/edit");
        assertThat(editForm.statusCode()).isEqualTo(200);
        assertThat(editForm.body()).contains(shop.getName()).contains(oldTag).contains(keptTag);

        HttpResponse<String> submission = postForm("/shops/" + shop.getId() + "/edit",
            "name=" + formValue("  " + newName + "  ")
                + "&description=" + formValue("After editing")
                + "&tags=" + formValue(keptTag)
                + "&tags=" + formValue(newTag.toUpperCase()));

        assertThat(submission.statusCode()).isBetween(300, 399);
        URI detailsPageUri = URI.create(submission.headers().firstValue("Location").orElseThrow());
        assertThat(detailsPageUri.getPath()).startsWith("/shops/" + shop.getId());

        HttpResponse<String> detailsPage = getPage(detailsPageUri.getRawPath());
        assertThat(detailsPage.statusCode()).isEqualTo(200);
        assertThat(detailsPage.body())
            .contains("Shop details")
            .contains("Changes saved")
            .contains(newName)
            .contains("After editing")
            .contains(keptTag)
            .contains(newTag)
            .doesNotContain(oldTag);

        Shop saved = shopRepository.findById(shop.getId()).orElseThrow();
        assertThat(saved.getName()).isEqualTo(newName);
        assertThat(saved.getDescription()).isEqualTo("After editing");
        assertThat(idsOfShopsTagged(keptTag)).containsExactly(shop.getId());
        assertThat(idsOfShopsTagged(newTag)).containsExactly(shop.getId());
        assertThat(idsOfShopsTagged(oldTag)).doesNotContain(shop.getId());
    }

    @Test
    void anotherMerchantCannotOpenOrEditTheShop() throws Exception {
        Shop shop = createShop();
        String shopPath = "/shops/" + shop.getId();

        // A second merchant in their own browser session
        HttpClient otherMerchant = HttpClient.newBuilder()
            .cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL))
            .build();
        String otherCsrfToken = WebLogin.logInAsNew(Role.MERCHANT, userAccountService, otherMerchant, port);

        for (String path : List.of(shopPath, shopPath + "/edit")) {
            HttpRequest open = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).build();
            assertThat(otherMerchant.send(open, HttpResponse.BodyHandlers.ofString()).statusCode())
                .as(path).isEqualTo(403);
        }

        HttpRequest save = HttpRequest.newBuilder(URI.create("http://localhost:" + port + shopPath + "/edit"))
            .header("Content-Type", "application/x-www-form-urlencoded")
            .header(WebLogin.CSRF_HEADER, otherCsrfToken)
            .POST(HttpRequest.BodyPublishers.ofString("name=" + formValue("Taken Over")))
            .build();
        assertThat(otherMerchant.send(save, HttpResponse.BodyHandlers.ofString()).statusCode()).isEqualTo(403);
        assertThat(shopRepository.findById(shop.getId()).orElseThrow().getName()).isEqualTo(shop.getName());

        // The owner can still open it
        assertThat(getPage(shopPath + "/edit").statusCode()).isEqualTo(200);
    }
}
