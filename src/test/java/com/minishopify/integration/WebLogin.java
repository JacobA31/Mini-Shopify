package com.minishopify.integration;

import com.minishopify.dto.RegistrationForm;
import com.minishopify.model.Role;
import com.minishopify.service.UserAccountService;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Logs a test's {@link HttpClient} in through the real login form, the way a browser does.
 *
 * <p>The client needs a cookie jar ({@code CookieManager}) so it keeps its session. Every POST
 * must also send the session's CSRF token, for example as the {@value #CSRF_HEADER} header.
 * The token changes when the client logs in, so use the one these methods return.
 */
final class WebLogin {

    static final String PASSWORD = "test-password";
    static final String CSRF_HEADER = "X-CSRF-TOKEN";

    // Thymeleaf adds <input type="hidden" name="_csrf" value="..."> to every th:action form
    private static final Pattern CSRF_INPUT = Pattern.compile("name=\"_csrf\" value=\"([^\"]+)\"");

    private WebLogin() {
    }

    /** Creates an account with a unique username and the given role, and returns the username. */
    static String createAccount(UserAccountService accounts, Role role) {
        RegistrationForm form = new RegistrationForm();
        form.setUsername(role.name().toLowerCase() + "-" + UUID.randomUUID().toString().substring(0, 8));
        form.setPassword(PASSWORD);
        form.setConfirmPassword(PASSWORD);
        form.setRole(role);
        return accounts.register(form).getUsername();
    }

    /** Creates a new account with the given role, logs the client in, and returns its CSRF token. */
    static String logInAsNew(Role role, UserAccountService accounts, HttpClient http, int port) throws Exception {
        String username = createAccount(accounts, role);
        HttpResponse<String> response = logIn(username, PASSWORD, http, port);
        assertThat(response.statusCode()).isEqualTo(302);
        assertThat(response.headers().firstValue("Location").orElseThrow()).doesNotContain("error");
        return csrfToken(http, port);
    }

    /** Submits the login form and returns Spring Security's response (a redirect). */
    static HttpResponse<String> logIn(String username, String password, HttpClient http, int port)
            throws Exception {
        String body = "username=" + URLEncoder.encode(username, StandardCharsets.UTF_8)
                + "&password=" + URLEncoder.encode(password, StandardCharsets.UTF_8);
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/login"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .header(CSRF_HEADER, csrfToken(http, port))
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }

    /** The CSRF token of the client's current session, read from the login form. */
    static String csrfToken(HttpClient http, int port) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/login")).build();
        String page = http.send(request, HttpResponse.BodyHandlers.ofString()).body();
        Matcher matcher = CSRF_INPUT.matcher(page);
        assertThat(matcher.find()).as("login page has a CSRF token").isTrue();
        return matcher.group(1);
    }

}
