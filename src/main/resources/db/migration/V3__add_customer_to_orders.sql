-- Sprint 3, customer order history: remember which customer placed each order.
-- Stores the login username (what Spring Security's Principal.getName() returns).
-- Orders placed before login existed keep null and aren't shown in anyone's order history.
--
-- If someone else merges a V3 migration before this one, rename this file to the next free
-- number (see CONTRIBUTING.md, "Changing the database schema").

alter table customer_orders add column customer_username varchar(100);

create index idx_customer_orders_customer on customer_orders (customer_username);