# Architecture

This document describes how the code is organised and the design decisions behind it, as of the
final release (Sprint 3). The README's [UML](../README.md#models-uml-class-diagram) and
[database schema](../README.md#database-schema) sections are the reference for the entities and tables.
The domain model below is the same diagram as the README's.

## Tech stack

| Concern         | Choice                                   | Why                                                    |
|-----------------|------------------------------------------|--------------------------------------------------------|
| Language        | Java 17                                  | LTS, supported by Spring Boot 4 and Azure App Service  |
| Framework       | Spring Boot 4.1 (Spring MVC)             | Required by the course                                 |
| Views           | Thymeleaf (server-side rendered HTML)    | Fits Spring MVC; no separate frontend build            |
| Security        | Spring Security (form login, BCrypt)     | Roles and URL rules in one place; CSRF protection on by default |
| Persistence     | Spring Data JPA + Hibernate              | ORM maps our `@Entity` classes to tables               |
| Schema          | Flyway migrations (`db/migration`)       | Versioned schema changes that keep the live data       |
| Database        | H2: in memory locally, a file on Azure   | Zero setup; see [Open decisions](#open-decisions)      |
| Build           | Maven (via `./mvnw` wrapper)             | `pom.xml` in the root, as required                     |
| CI/CD           | GitHub Actions → Azure App Service       | Test every PR, deploy every merge to `main`            |
| Tests           | JUnit 5, Mockito, MockMvc, AssertJ, Selenium; Jasmine and Playwright (Node) | See [Testing strategy](#testing-strategy) |

## Layers

A classic layered MVC architecture. Each request passes Spring Security's filter chain first. Controllers
call services, and services call repositories. Controllers never use a repository directly.

```mermaid
flowchart LR
    B[Browser] -->|HTTP| F["Spring Security<br/>filter chain"]
    F --> C["controller<br/>@Controller"]
    C -->|DTOs as model attributes| V["templates<br/>Thymeleaf views"]
    C --> S["service<br/>@Service, @Transactional"]
    S --> R["repository<br/>Spring Data JPA"]
    R --> DB[(H2 database)]
    S -.uses.-> M["model<br/>@Entity"]
    R -.persists.-> M
    S -.session.-> K["Cart<br/>@SessionScope"]
```

Which controller uses which service, and which service uses which repository:

```mermaid
flowchart LR
    subgraph controller
        HomeController
        CatalogController
        ProductDetailsController
        ShopController
        ProductController
        CartController
        CheckoutController
        OrderHistoryController
        MerchantDashboardController
        AccountController
    end
    subgraph service
        ShopService
        CatalogService
        ProductService
        CartService
        CheckoutService
        OrderHistoryService
        MerchantDashboardService
        UserAccountService
    end
    subgraph repository
        ShopRepository
        TagRepository
        ProductRepository
        CustomerOrderRepository
        UserAccountRepository
    end
    HomeController --> ShopService
    CatalogController --> CatalogService
    ProductDetailsController --> ProductService
    ShopController --> ShopService
    ProductController --> ProductService & ShopService
    CartController --> CartService
    CheckoutController --> CheckoutService & CartService
    OrderHistoryController --> OrderHistoryService
    MerchantDashboardController --> MerchantDashboardService & ShopService
    AccountController --> UserAccountService
    MerchantDashboardService --> ShopService
    ShopService --> ShopRepository & TagRepository & UserAccountRepository
    CatalogService --> ShopRepository & ProductRepository
    ProductService --> ProductRepository & ShopRepository
    CartService --> ProductRepository
    CheckoutService --> ProductRepository & CustomerOrderRepository
    OrderHistoryService --> CustomerOrderRepository
    MerchantDashboardService --> ShopRepository & CustomerOrderRepository
    UserAccountService --> UserAccountRepository
```

`CartService` and `CheckoutService` also use the session-scoped `Cart`. `UserAccountService` is the
`UserDetailsService` that Spring Security uses to log people in. `DemoDataSeeder` (in `config/`) adds
its demo data through `ShopService`, `ProductService`, and `UserAccountService`.

## Package layout

```
src/main/java/com/minishopify/
├── MiniShopifyApplication.java   Spring Boot entry point
├── model/        @Entity classes and the Role enum. Must match the Flyway migrations; shown in the README UML diagram.
├── repository/   Spring Data JPA interfaces (ShopRepository, ProductRepository, ...)
├── service/      Use cases and business rules; @Transactional boundaries; the session-scoped Cart
├── controller/   @Controller classes: thin, call a service, return a view name
├── dto/          Form objects with Bean Validation (ShopForm, ProductForm, RegistrationForm, @ValidImage)
│                 and read-only views for pages (ShopDetails, ShopCatalog, CartView, OrderView, ...)
├── exception/    Custom exceptions; the not-found ones and NotShopOwnerException carry @ResponseStatus
└── config/       SecurityConfig, and DemoDataSeeder (demo accounts, shops, products, and pictures)

src/main/resources/
├── application.properties          Settings for local runs and tests (in-memory H2)
├── application-azure.properties    Overrides for the live app (H2 file on /home)
├── db/migration/ Flyway migrations V1__ to V4__: the DB schema (see CONTRIBUTING.md)
├── demo-images/  Pictures for the demo products, loaded by DemoDataSeeder
├── templates/    Thymeleaf views: index.html (home page), one folder per feature (shops/, products/,
│   │             cart/, checkout/, orders/, merchant/, account/), and error/403.html and error/404.html
│   ├── fragments/layout.html          Shared <head>, header with role-based navigation, and footer
│   └── fragments/product-image.html   A product's picture, or the placeholder
└── static/       css/, js/ (shop-form.js: tag chips; product-form.js: remove a picture), images/placeholder.svg

src/test/java/com/minishopify/    Mirrors the main packages, plus integration/ and ui/ (Selenium)
src/test/js/                      Jasmine unit tests for the page scripts
e2e/                              Playwright end-to-end tests; e2e/smoke runs against the live app
```

**Rules of thumb**

- **Controllers never touch repositories.** Go through a service. This keeps business rules
  (like inventory checks) in one testable place.
- **Business rules live in services**, not in controllers or templates.
- **Forms bind to DTOs, not entities.** The service maps DTO → entity. Most pages also get read-only
  DTOs built in the service, because `spring.jpa.open-in-view=false` means lazy relations can't be
  loaded while the view renders. The merchant's product pages (`Shop` and `Product`) and the checkout
  confirmation (`CustomerOrder`) still render entities. Their services load everything those pages
  need first.
- **One feature = files in several layers.** For example, "create a shop" touches
  `model/Shop`, `repository/ShopRepository`, `service/ShopService`, `dto/ShopForm`,
  `controller/ShopController`, and `templates/shops/new.html`. Because each feature gets its own
  files, people working on different features rarely hit merge conflicts.

## Domain model

```mermaid
classDiagram
    direction LR
    class Shop {
        Long id
        String name
        String description
    }
    class Tag {
        Long id
        String name
    }
    class Product {
        Long id
        String name
        String description
        BigDecimal price
        int inventory
        byte[] image
        String imageContentType
        Long version
    }
    class CustomerOrder {
        Long id
        LocalDateTime placedAt
        BigDecimal total
        String customerUsername
    }
    class OrderLine {
        Long id
        int quantity
        BigDecimal unitPrice
    }
    class UserAccount {
        Long id
        String username
        String passwordHash
        Role role
    }
    class Role {
        <<enumeration>>
        MERCHANT
        CUSTOMER
    }
    UserAccount --> Role : role
    Shop "*" --> "0..1" UserAccount : owner
    Shop "*" -- "*" Tag : tags
    Product "*" --> "1" Shop : shop
    CustomerOrder "1" *-- "1..*" OrderLine : lines
    OrderLine "*" --> "1" Product
    CustomerOrder ..> UserAccount : customerUsername
```

Design notes:

- **Shop ↔ Tag is many-to-many** (join table `shop_tags`), so customers can find shops by category.
  `ShopService` trims and lowercases every tag and reuses an existing `Tag` with the same name.
  `tags.name` is unique.
- **Home page listing** (`ShopService.findShops`): a search matches shop names (case-insensitive substring)
  and tag names (exact, case-insensitive). Otherwise a tag filter shows the shops with that tag, and
  with neither, every shop is shown. Results are always sorted A–Z. The tag links list only tags
  that at least one shop uses.
- **Shopping cart lives in the HTTP session** (a `@SessionScope` `Cart` bean holding product ids and
  quantities), not in the database. Only a completed checkout is persisted as a `CustomerOrder`.
  `CartService` never lets the cart hold more than is in stock.
- **Checkout is one `@Transactional` service method**. It reloads each product, checks every line
  (`quantity <= inventory`) before changing anything, then decrements inventory and saves the order.
  If any line fails, the whole checkout rolls back and the cart page shows the error
  (`InsufficientInventoryException`, `EmptyCartException`, or a removed product).
- **`@Version` on `Product`** (optimistic locking) prevents two simultaneous checkouts from
  both buying the last item. The loser gets an `OptimisticLockingFailureException`, and the cart page
  asks them to try again.
- **`OrderLine.unitPrice`** stores the price at the time of purchase, so later price changes
  don't affect past orders.
- **Don't name an entity `Order`**: `ORDER` is a reserved SQL word and breaks the generated
  schema. Hence `CustomerOrder`.
- **Product images are stored in the database** (`@Lob byte[]` plus its content type), which avoids
  having to manage files on Azure. They are served by `GET /products/{id}/image` and
  `GET /shops/{shopId}/products/{id}/image`, with `X-Content-Type-Options: nosniff`. `@ValidImage`
  accepts JPEG, PNG, GIF, or WebP up to 2 MB, and the multipart limit is 5 MB. Products without a picture
  show `static/images/placeholder.svg`.
- **Merchant/customer accounts** are one `UserAccount` entity with a `role` (`MERCHANT` or
  `CUSTOMER`). Usernames are stored in lowercase, and only a BCrypt hash of the password is kept.
  See [Open decisions](#open-decisions).
- **A merchant's orders** are found through `OrderLine → Product → Shop`, so `CustomerOrder` doesn't
  need a shop column. One order can contain products from several shops.
- **Errors:** there is no `@ControllerAdvice`. `ShopNotFoundException`, `ProductNotFoundException`,
  and `OrderNotFoundException` are annotated `@ResponseStatus(NOT_FOUND)`, and `NotShopOwnerException`
  `@ResponseStatus(FORBIDDEN)`. Spring Boot then shows `templates/error/404.html` or `403.html`.
  Inventory and cart errors are caught in the controller and shown as a message on the cart or catalog page.

### Security and pages

`config/SecurityConfig` maps URLs to roles. The table lists every page and endpoint:

| Path                                                              | Controller                   | Who can open it |
|-------------------------------------------------------------------|------------------------------|-----------------|
| `GET /` (`?query=`, `?tag=`)                                      | `HomeController`             | Everyone        |
| `GET /shops/{id}/catalog`                                         | `CatalogController`          | Everyone        |
| `GET /products/{id}`                                              | `ProductDetailsController`   | Everyone        |
| `GET /products/{id}/image`, `GET /shops/{id}/products/{id}/image` | `ProductController`          | Everyone        |
| `/cart`, `POST /cart/add`, `/cart/update`, `/cart/remove`         | `CartController`             | Everyone        |
| `GET/POST /login`, `GET/POST /register`, `POST /logout`           | `AccountController` / Spring Security | Everyone |
| `/actuator/health`                                                | Spring Boot Actuator         | Everyone (Azure health check, CI smoke test) |
| `/css/**`, `/js/**`, `/images/**`, `/error`                       | Static files / Spring Boot   | Everyone        |
| `GET /shops/new`, `POST /shops`, `GET /shops/created`             | `ShopController`             | `MERCHANT`      |
| `GET /shops/{id}`, `GET/POST /shops/{id}/edit`                    | `ShopController`             | `MERCHANT`, owner only |
| `/shops/{id}/products`, `.../products/new`, `.../products/{id}/edit` | `ProductController`       | `MERCHANT`, owner only |
| `GET /merchant/shops`                                             | `MerchantDashboardController` | `MERCHANT`     |
| `GET /shops/{id}/orders`                                          | `MerchantDashboardController` | `MERCHANT`, owner only |
| `GET/POST /checkout`, `GET /checkout/confirmation/{id}`           | `CheckoutController`         | `CUSTOMER` (the confirmation page: only the customer who placed the order) |
| `GET /orders`, `GET /orders/{id}`                                 | `OrderHistoryController`     | `CUSTOMER`, own orders only |

- A visitor who opens a protected page is sent to `/login` and back afterwards. A logged-in user
  with the wrong role gets the 403 page.
- **Owner only** is checked by `ShopService.checkOwner` before any data is loaded: a missing shop gives
  404, and another merchant's (or an unowned) shop gives 403.
- **Own orders only:** another customer's order gives 404 rather than 403, so order numbers can't be
  guessed.
- The header (`fragments/layout.html`) shows links by role. Merchants see *My shops* and *Create a shop*.
  Customers see *Cart* and *My orders*. Visitors see *Create a shop*, *Cart*, *Log in*, and *Register*.
- CSRF protection is on, and Thymeleaf adds the token to every `th:action` form. A second filter chain
  opens the H2 console without CSRF, but only when DevTools turns the console on (local runs, never
  the JAR on Azure).

### Merchant dashboard

- `MerchantDashboardController` handles `/merchant/shops` and `/shops/{shopId}/orders`.
  `SecurityConfig` requires the `MERCHANT` role, and the shared header shows **My shops** only to merchants.
- `MerchantDashboardService.getShops` uses the authenticated username to query only owned shops,
  sorted by name and id, and returns `ShopDetails` DTOs.
- `getShopOrders` calls `ShopService.checkOwner` before querying orders: another owner gets 403,
  a missing shop gets 404. The repository uses an `exists` query to find orders for the shop
  and fetches their lines and products before the transaction ends.
- The service filters each order to that shop's lines and computes its subtotal from saved
  checkout prices. The resulting `OrderView` and `OrderLineView` DTOs contain no other shop's items
  or sales totals. The full stored order and the customer's order history remain unchanged.
- `merchant/shops.html` links to existing details, products, and edit pages, plus the shop's orders.
  `merchant/orders.html` displays the filtered orders. Both use existing layout and table styles
  and include messages for empty results.

### Customer order history

- `CheckoutController` passes the logged-in username to `CheckoutService.checkout`, which stores it in
  `CustomerOrder.customerUsername`.
- `OrderHistoryService` queries by that username only (`findByCustomerUsernameOrderByPlacedAtDescIdDesc`,
  `findDetailedByIdAndCustomerUsername`), loading lines, products, and shops with an entity graph, and
  returns `OrderView` DTOs.

## Testing strategy

| Kind                 | Annotation / tool                     | What it covers                          | Where                              |
|----------------------|---------------------------------------|-----------------------------------------|------------------------------------|
| Unit                 | Plain JUnit + Mockito                 | Service logic with mocked repositories  | `service/*Test`, `config/DemoDataSeederTest`, `dto/*Test` |
| Web slice            | `@WebMvcTest` + `MockMvc`             | Controller routing, validation, views, role rules | `controller/*ControllerTest`       |
| Persistence slice    | `@DataJpaTest`                        | Custom repository queries, mappings     | `repository/*RepositoryTest`       |
| Integration          | `@SpringBootTest` (random port) + `HttpClient` | A full use case through all layers over real HTTP, with login, session cookie, and CSRF | `integration/*IntegrationTest`     |
| Browser (Java)       | Selenium WebDriver + Chrome           | Adding a product picture, then removing it while editing | `ui/ProductImageBrowserTest`       |
| JavaScript unit      | Jasmine + jsdom                       | `shop-form.js` and `product-form.js` against the real templates | `src/test/js/*.spec.js`            |
| End-to-end           | Playwright (Chromium, Firefox, WebKit) | Create a shop, search by tag, cart and checkout, inventory limit | `e2e/*.spec.ts`                    |
| Smoke                | Playwright                            | Read-only checks against the live app after each deploy | `e2e/smoke/`                       |

Every PR that adds behaviour should add tests. `./mvnw verify` runs all the Java tests (252 at the
final release), locally and in CI. `npm run test:js` and `npm run test:e2e` run the Node tests.
CI runs all of them, and deploys only if every job passes (see `.github/workflows/ci-cd.yml`).

## Open decisions

All three were decided as a team. The outcomes are recorded here:

1. **Persistence on Azure.** ✅ *Decided in Sprint 2 (#21).* In-memory H2 lost all data on every
   deploy and restart. Options were: (a) keep in-memory and seed demo data on startup;
   (b) H2 file on Azure's persistent `/home` disk; (c) Azure Database for PostgreSQL.
   **Outcome: (b), plus seeding and Flyway.**
   - The `azure` profile (`application-azure.properties`, turned on by the App Service setting
     `SPRING_PROFILES_ACTIVE=azure`) uses `jdbc:h2:file:/home/data/minishopify`. Local runs and tests
     keep in-memory H2.
   - The schema is managed by Flyway migrations, with `ddl-auto=validate`. `ddl-auto=update` was
     rejected: on a database that keeps its data, it can't rename or drop columns, and it fails on
     new `not null` columns once tables have rows.
   - `DemoDataSeeder` adds demo shops and products on startup when there are no shops, so the live
     app is never empty. Turned off in tests (`minishopify.seed.enabled=false`).
   - Why not PostgreSQL: free, no extra Azure resource, and the same engine we use locally.
     Trade-off: H2 allows only one process to open the file, so the App Service must stay at one
     instance. If deploys start failing with `Database may be already in use`, revisit (c).
2. **Authentication.** ✅ *Decided in Sprint 3 (#33).* Sprints 1–2 had no login, so anyone could
   create or edit any shop. **Outcome:** Spring Security form login (`config/SecurityConfig`) with a
   `UserAccount` entity (`V2__create_user_accounts.sql`) and `MERCHANT` / `CUSTOMER` roles.
   - Passwords are stored as BCrypt hashes. Usernames are case-insensitive (stored in lowercase).
     Registration requires a 3–30 character username and an 8–72 character password (BCrypt only
     reads 72 bytes).
   - Public: home, search, catalogs, product details, product pictures, the cart, `/login`, `/register`,
     static files (CSS, JS, and the placeholder picture), and `/actuator/health`. `MERCHANT`: `/merchant/**` and every other `/shops/**` page.
     `CUSTOMER`: `/checkout/**` and `/orders/**`.
     Everything else needs a login. A wrong role gets the 403 page (`templates/error/403.html`).
     See [Security and pages](#security-and-pages) for the full table.
   - CSRF protection stays on; Thymeleaf adds the token to every `th:action` form.
   - A visitor's *Checkout* button is a `GET /checkout`, so Spring Security sends them to log in and
     then back to the cart, which survives the login because it lives in the session.
   - `DemoDataSeeder` creates `demo-merchant` and `demo-customer` (see the README) if they don't exist.
   - `Shop.owner` is a `UserAccount` relationship added by V4 (#52). New shops get the logged-in merchant
     as owner. The column permits null for legacy data; the migration assigns existing shops to
     `demo-merchant` when that account exists, and ownership checks reject unowned shops.
   - `CustomerOrder.customerUsername` is the customer's username stored by V3 (#46), not an account
     relationship. Customer order history queries this value; it is null for legacy orders.
3. **JavaScript.** ✅ **Outcome:** plain server-rendered forms throughout, with no `fetch` calls. Two
   small page scripts improve the forms: `shop-form.js` turns tags into removable chips, and
   `product-form.js` lets a merchant remove a product's current picture while editing. Both have
   Jasmine tests. "Add to cart without a page reload" was left as future work.

## Work split

Each person owns a vertical slice end to end (model → view → tests) and reviews the others. The
issues each person completed in each sprint are in the README's
[*Current state*](../README.md#current-state) section and the
[milestones](https://github.com/JacobA31/Mini-Shopify/milestones).

| Slice                  | Scope                                                              |
|------------------------|--------------------------------------------------------------------|
| Shops                  | Create/edit shop form, tags/categories, shop ownership, shop page, merchant dashboard |
| Products               | Add/edit products with description, picture, price, and inventory; product details page |
| Discovery              | Home page shop list, search shops by name and by tag, tag filter, browse a shop's catalog |
| Cart & checkout        | Session cart, checkout, inventory enforcement, order confirmation and history |
| Platform               | CI/CD, Azure, persistence, login and security                      |
