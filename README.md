# Mini-Shopify

[![CI/CD](https://github.com/JacobA31/Mini-Shopify/actions/workflows/ci-cd.yml/badge.svg)](https://github.com/JacobA31/Mini-Shopify/actions/workflows/ci-cd.yml)

SYSC 4806 term project: a small e-commerce platform built with Spring MVC.

- **Live app:** https://mini-shopify-hhamccftdqg3fegq.canadacentral-01.azurewebsites.net/
- **Kanban board:** [Mini-Shopify Kanban](https://github.com/users/JacobA31/projects/4) (columns: Backlog, In progress, Completed)
- **Sprints:** [milestones](https://github.com/JacobA31/Mini-Shopify/milestones), one per sprint
- **Architecture:** [`docs/architecture.md`](docs/architecture.md)
- **How we work:** [`CONTRIBUTING.md`](CONTRIBUTING.md)

## About

Merchants create a shop by filling in a form with the shop's name, its categories/tags, and other details.
They then upload products with a description, picture, and inventory count. Customers find a shop by
name or by category/tag, browse its product catalog, add one or more products to a shopping cart, and
check out. Purchases are simulated, but they can never exceed the available inventory.

## Team

| Name              | GitHub                                              | Main area                   |
|-------------------|-----------------------------------------------------|-----------------------------|
| Ihsan Jacob Aydin | [JacobA31](https://github.com/JacobA31)             | Repo setup, CI/CD, Azure    |
| Fareed El Bokl    | [FareedElbokl](https://github.com/FareedElbokl)     | Shops                       |
| Radhe Patel       | [radhepatel55](https://github.com/radhepatel55)     | Products                    |
| Mahdi Bouakline   | [BouaklineMahdi](https://github.com/BouaklineMahdi) | Shop catalog                |
| Tabia Farid       | [tabiafarid](https://github.com/tabiafarid)         | Search                      |

## Running locally

Requires JDK 17+. Maven is not required; the wrapper downloads it.

```bash
./mvnw spring-boot:run     # http://localhost:8080
./mvnw verify              # compile, run tests, and build target/mini-shopify.jar
java -jar target/mini-shopify.jar
```

Locally the database is in memory and starts with a few demo shops and products. On Azure it is an
H2 file that survives restarts and redeploys. The schema comes from the Flyway migrations in
`src/main/resources/db/migration`: **if you change an entity, add a migration**
(see [CONTRIBUTING.md](CONTRIBUTING.md#changing-the-database-schema)).

### Demo accounts

Anyone can browse, search, and fill a cart without logging in. Creating and editing shops and
products needs a **merchant** account, and checking out needs a **customer** account. Register your
own at `/register`, or use the demo accounts that are created on startup (locally and on the live app):

| Role     | Username        | Password      |
|----------|-----------------|---------------|
| Merchant | `demo-merchant` | `merchant123` |
| Customer | `demo-customer` | `customer123` |

They are defined in `config/DemoDataSeeder`; keep this table in sync with it.

### Merchant dashboard

Log in as a merchant and click **My shops** (`/merchant/shops`). It lists only your shops, sorted
by name, with links to each shop's details, products, edit page, and orders. You can also create
a shop from this page. A new merchant sees an empty message until they create their first shop.

**Orders** (`/shops/{shopId}/orders`) lists orders for that shop, newest first, with product names,
quantities, prices paid, and a shop total. An order may include products from several shops:
each shop's page shows only its own items and subtotal, using the prices saved at checkout.
Only the owner can open the shop's orders (another merchant gets 403, an unknown shop gets 404).
Customers cannot open either merchant page, and visitors are redirected to log in.

### My orders

Log in as a customer and click **My orders** (`/orders`). It lists your orders, newest first, and
each one opens a details page (`/orders/{orderId}`) with the products, quantities, prices paid, and
total. Another customer's order number gives a 404, so order numbers can't be guessed. The same rule
applies to the confirmation page shown after checkout.

### End-to-end browser tests (Playwright)

Apart from one Selenium test (`ui/ProductImageBrowserTest`, which needs Chrome), the Java tests never
run JavaScript or click through pages in a browser. The Playwright tests in `e2e/` do. They need Node 22
or newer.

```bash
npm ci                       # once, and after package.json changes
npx playwright install       # once: downloads Chromium, Firefox, and WebKit
./mvnw package -DskipTests   # build target/mini-shopify.jar, which Playwright starts on :8080
npm run test:e2e             # run the tests in all three browsers
npm run test:e2e:ui          # UI mode: pick tests, watch them run, step through each action
npm run typecheck            # check the tests' TypeScript for mistakes, without running them
```

If the app is already running on port 8080 (e.g. `./mvnw spring-boot:run`), Playwright uses it
instead of starting the JAR, so restart it after changing code. See
[CONTRIBUTING.md](CONTRIBUTING.md#client-side-tests) for writing tests and the Jasmine unit tests.

## Milestones

| Milestone           | Demo date | Goal                                              |
|---------------------|-----------|---------------------------------------------------|
| 1: Early prototype  | Nov 12    | One use case working end to end; CI + Azure live  |
| 2: Alpha release    | Nov 26    | Several related features usable together          |
| 3: Final demo       | Dec 10    | Feature-complete with login, no dangling links    |

## Current state

_Summarised from the [Kanban board](https://github.com/users/JacobA31/projects/4) on 2026-12-07.
Keep this in sync with the board before every milestone._

**Sprint 3 ([Sprint 3 – Final](https://github.com/JacobA31/Mini-Shopify/milestone/3), demo Dec 10):**
All planned features are completed and deployed. 252 Java tests pass, plus the Jasmine and
Playwright tests, all run in CI.

| Column        | Issue                                                                                                                    | Owner          |
|---------------|--------------------------------------------------------------------------------------------------------------------------|----------------|
| Completed     | [#33](https://github.com/JacobA31/Mini-Shopify/issues/33) Login and registration with merchant and customer roles       | JacobA31       |
| Completed     | [#52](https://github.com/JacobA31/Mini-Shopify/issues/52) Shops belong to the merchant who created them; only the owner can edit a shop or its products | tabiafarid     |
| Completed     | [#55](https://github.com/JacobA31/Mini-Shopify/issues/55) Merchant dashboard with My shops and shop orders               | FareedElbokl   |
| Completed     | [#46](https://github.com/JacobA31/Mini-Shopify/issues/46) Customer order history: link orders to the customer and add a My orders page | BouaklineMahdi |
| Completed     | [#48](https://github.com/JacobA31/Mini-Shopify/issues/48) Pictures for the demo products, a placeholder when a product has no picture, and a product details page | radhepatel55   |
| Completed     | [#53](https://github.com/JacobA31/Mini-Shopify/issues/53) Home page lists all shops sorted by name and lets customers filter by tag | tabiafarid     |
| Completed     | [#35](https://github.com/JacobA31/Mini-Shopify/issues/35) Run the client-side tests in CI, and smoke test Azure after each deploy | JacobA31       |
| Completed     | [#36](https://github.com/JacobA31/Mini-Shopify/issues/36) Playwright end-to-end tests for cart, checkout and the inventory limit | BouaklineMahdi |
| Completed     | [#37](https://github.com/JacobA31/Mini-Shopify/issues/37) Selenium WebDriver test for removing a product picture         | radhepatel55   |
| Completed     | [#38](https://github.com/JacobA31/Mini-Shopify/issues/38) Jasmine + jsdom unit tests for the shop form tag chips         | FareedElbokl   |
| Completed     | [#39](https://github.com/JacobA31/Mini-Shopify/issues/39) Set up Playwright and add a search-by-tag end-to-end test      | tabiafarid     |
| Completed     | [#34](https://github.com/JacobA31/Mini-Shopify/issues/34) Final pass: README, UML, DB schema, and architecture doc       | JacobA31       |

**Sprint 2 ([Sprint 2 – Alpha](https://github.com/JacobA31/Mini-Shopify/milestone/2), demo Nov 26):**
All 5 planned features completed and deployed. 138 tests pass in CI.

| Column        | Issue                                                                                                                    | Owner          |
|---------------|--------------------------------------------------------------------------------------------------------------------------|----------------|
| Completed     | [#19](https://github.com/JacobA31/Mini-Shopify/issues/19) Shopping cart kept in the session: add, view, change quantity, remove | BouaklineMahdi |
| Completed     | [#21](https://github.com/JacobA31/Mini-Shopify/issues/21) Keep data on Azure across restarts, and seed demo shops and products | JacobA31       |
| Completed     | [#23](https://github.com/JacobA31/Mini-Shopify/issues/23) Product pictures: upload one with each product and show it in the catalog | radhepatel55   |
| Completed     | [#24](https://github.com/JacobA31/Mini-Shopify/issues/24) Merchant edits a shop and its products                         | tabiafarid     |
| Completed     | [#25](https://github.com/JacobA31/Mini-Shopify/issues/25) Checkout in one transaction that checks and decrements inventory | FareedElbokl   |

**Sprint 1 ([Sprint 1 – Prototype](https://github.com/JacobA31/Mini-Shopify/milestone/1), demo Nov 12):**
All 9 issues completed: project setup, CI/CD and Azure ([#3](https://github.com/JacobA31/Mini-Shopify/issues/3)–[#6](https://github.com/JacobA31/Mini-Shopify/issues/6)),
create a shop ([#7](https://github.com/JacobA31/Mini-Shopify/issues/7)), add products ([#8](https://github.com/JacobA31/Mini-Shopify/issues/8)),
search shops ([#9](https://github.com/JacobA31/Mini-Shopify/issues/9)), view a catalog ([#10](https://github.com/JacobA31/Mini-Shopify/issues/10)),
and integration tests for every feature ([#16](https://github.com/JacobA31/Mini-Shopify/issues/16)).

**What works today:**

- **Accounts:** anyone can register as a merchant or a customer and log in. Visitors can browse,
  search, and fill a cart without an account. Merchants manage shops, and customers check out
  (see [Demo accounts](#demo-accounts)).
- **Merchants** create a shop with a name, description, and tags, add products with a description (up to 255 characters),
  price, inventory, and an optional picture (JPEG, PNG, GIF, or WebP, up to 2 MB), and edit the shop and
  its products afterwards (including replacing or removing the picture). A shop belongs to the merchant
  who created it, and only that merchant can open its management pages. Another merchant gets the 403 page.
- **My shops** gives merchants management links for their own shops and shows each shop's orders,
  with only that shop's purchased items and totals.
- **Home page** lists every shop A–Z with its tags. Customers can filter by a tag or search by shop
  name or tag.
- **Customers** browse a shop's catalog, open a product's details page, and put products in a cart
  kept in their session. A product without a picture shows a placeholder. They can change quantities
  or remove items, then check out.
- **Checkout** runs in one transaction: it re-reads inventory, rejects anything out of stock, saves the
  order with each item's price, decrements inventory, and shows an order confirmation. If any item fails,
  nothing changes. `@Version` on `Product` stops two checkouts from both buying the last item.
- **My orders** lists a customer's past orders, newest first, with the details of each one. A customer
  can only open their own orders.
- **Data survives** deploys and restarts on Azure (H2 file + Flyway migrations). An empty database is
  seeded with four demo shops (owned by `demo-merchant`) and their products, most with pictures.
- Every feature has unit, controller, and integration tests. A Selenium test, Jasmine tests, and
  Playwright tests cover the browser side. CI runs them on every pull request and push. Every push to
  `main` deploys to the [live app](https://mini-shopify-hhamccftdqg3fegq.canadacentral-01.azurewebsites.net/),
  and smoke tests then run against it.

**Known limitations:**

- Purchases are simulated: there is no payment, shipping, or email.
- The cart lives in the HTTP session, so it is lost when the session expires or the browser changes.
- Shops and products can be created and edited but not deleted.
- Search matches shop names (substring) and tag names (exact); it does not search products.
- Orders placed before login existed (Sprints 1–2) have no customer and appear in no one's *My orders*.
- The H2 file database allows one App Service instance only (see
  [`docs/architecture.md`](docs/architecture.md#open-decisions)).

## Plan for next sprint

None: Sprint 3 was the last sprint, and the project ends with the final demo on **Dec 10**.
Ideas for future work that we didn't get to: search products across all shops, show "only N left" on
low-stock products, add to cart without a page reload, and delete shops and products.

## Models (UML class diagram)

```mermaid
classDiagram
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

The solid lines are JPA relationships. The dashed line is not one: `CustomerOrder` keeps only the
customer's username, as text (see the notes under the database schema). These `@Entity` classes are in
`com.minishopify.model`. Pages get their data from the DTOs in `com.minishopify.dto`, which are not shown.

## Database schema

Created by the Flyway migrations in `src/main/resources/db/migration` (Flyway's own
`flyway_schema_history` table is not shown).

```mermaid
erDiagram
    SHOPS {
        BIGINT id PK
        VARCHAR(255) name
        VARCHAR(255) description
        BIGINT owner_id FK "merchant who created it"
    }
    TAGS {
        BIGINT id PK
        VARCHAR(100) name UK
    }
    SHOP_TAGS {
        BIGINT shop_id PK, FK
        BIGINT tag_id PK, FK
    }
    PRODUCTS {
        BIGINT id PK
        VARCHAR(255) name
        VARCHAR(255) description
        DECIMAL price "precision 10, scale 2"
        INTEGER inventory
        BLOB image
        VARCHAR(255) image_content_type
        BIGINT version
        BIGINT shop_id FK
    }
    CUSTOMER_ORDERS {
        BIGINT id PK
        TIMESTAMP placed_at
        DECIMAL total "precision 12, scale 2"
        VARCHAR(100) customer_username "indexed; null for orders placed before login"
    }
    ORDER_LINES {
        BIGINT id PK
        INTEGER quantity
        DECIMAL unit_price "precision 10, scale 2"
        BIGINT customer_order_id FK
        BIGINT product_id FK
    }
    USER_ACCOUNTS {
        BIGINT id PK
        VARCHAR(30) username UK "stored in lowercase"
        VARCHAR(100) password_hash "BCrypt hash"
        VARCHAR(20) role "MERCHANT or CUSTOMER"
    }

    USER_ACCOUNTS |o--o{ SHOPS : owns
    SHOPS ||--o{ SHOP_TAGS : has
    TAGS ||--o{ SHOP_TAGS : labels
    SHOPS ||--o{ PRODUCTS : sells
    CUSTOMER_ORDERS ||--|{ ORDER_LINES : contains
    PRODUCTS ||--o{ ORDER_LINES : purchased_as
    USER_ACCOUNTS |o..o{ CUSTOMER_ORDERS : "places (by username, no FK)"
```

| Migration                         | Sprint | Adds                                                                  |
|-----------------------------------|--------|-----------------------------------------------------------------------|
| `V1__create_initial_schema.sql`   | 2      | `shops`, `tags`, `shop_tags`, `products`, `customer_orders`, `order_lines` |
| `V2__create_user_accounts.sql`    | 3      | `user_accounts`                                                       |
| `V3__add_customer_to_orders.sql`  | 3      | `customer_orders.customer_username` and its index                     |
| `V4__add_shop_owner.sql`          | 3      | `shops.owner_id` (FK to `user_accounts`); existing shops go to `demo-merchant` |

The solid relationship lines are foreign keys. `SHOP_TAGS` has a composite primary key made from
`shop_id` and `tag_id`. `tags.name` and `user_accounts.username` have unique constraints. Every `id`
is an identity column.

`SHOPS.owner_id` can be null only for shops created before accounts existed. V4 gives those to
`demo-merchant`. New shops always get the logged-in merchant, and an unowned shop can't be managed by anyone.

`CUSTOMER_ORDERS.customer_username` (dashed line) is the login name of the customer who placed the
order. It is plain text, not a foreign key. The *My orders* page (`/orders`) shows a customer only the
orders with their username, and the index added in V3 speeds up that lookup.

`ORDER_LINES` records the quantity and price of each product at checkout. A merchant's orders are found
through `ORDER_LINES → PRODUCTS → SHOPS`, so orders need no shop column, and one order can include
products from several shops. The `@Version` field on `Product` (`products.version`) lets Hibernate
detect concurrent inventory updates and prevent selling more than is in stock.
