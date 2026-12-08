package com.minishopify.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.boot.security.autoconfigure.web.servlet.PathRequest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Who can open which pages, plus form login and logout.
 *
 * <ul>
 *   <li>Public: home and search, shop catalogs, product details and pictures, the cart, login,
 *       registration, static files (CSS, JS, and the placeholder picture in {@code /images}), and
 *       {@code /actuator/health} (the Azure health check and CI smoke test use it).</li>
 *   <li>{@code MERCHANT}: {@code /merchant/**} and every other {@code /shops/**} page
 *       (create, details, edit, products, shop orders).</li>
 *   <li>{@code CUSTOMER}: checkout, the order confirmation, and My orders ({@code /orders/**}).</li>
 *   <li>Anything else needs a login.</li>
 * </ul>
 *
 * <p>Accounts are loaded by {@link com.minishopify.service.UserAccountService} (the only
 * {@code UserDetailsService} bean), and passwords are checked against BCrypt hashes. CSRF protection
 * is on: Thymeleaf adds the token to every {@code th:action} form automatically.
 */
@Configuration
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain appSecurity(HttpSecurity http) throws Exception {
        http
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/", "/login", "/register", "/error", "/css/**", "/js/**", "/images/**")
                        .permitAll()
                        .requestMatchers("/actuator/health").permitAll()
                        .requestMatchers("/cart", "/cart/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/products/*", "/products/*/image").permitAll()
                        .requestMatchers(HttpMethod.GET, "/shops/*/catalog", "/shops/*/products/*/image").permitAll()
                        .requestMatchers("/shops/**").hasRole("MERCHANT")
                        .requestMatchers("/merchant/**").hasRole("MERCHANT")
                        .requestMatchers("/checkout", "/checkout/**").hasRole("CUSTOMER")
                        .requestMatchers("/orders", "/orders/**").hasRole("CUSTOMER")
                        .anyRequest().authenticated())
                .formLogin(form -> form
                        .loginPage("/login")
                        .permitAll())
                .logout(logout -> logout
                        .logoutSuccessUrl("/login?logout")
                        .permitAll());
        return http.build();
    }

    /**
     * The H2 console (http://localhost:8080/h2-console), which DevTools turns on for local runs only.
     * It has its own database login, runs in frames, and posts forms without a CSRF token.
     * This chain doesn't exist on Azure or in tests, where the console is off.
     */
    @Bean
    @Order(1)
    @ConditionalOnBooleanProperty("spring.h2.console.enabled")
    public SecurityFilterChain h2ConsoleSecurity(HttpSecurity http) throws Exception {
        http
                .securityMatcher(PathRequest.toH2Console())
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
                .csrf(AbstractHttpConfigurer::disable)
                .headers(headers -> headers.frameOptions(HeadersConfigurer.FrameOptionsConfig::sameOrigin));
        return http.build();
    }

}
