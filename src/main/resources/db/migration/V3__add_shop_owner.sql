-- Sprint 3, shop ownership (#52): every shop belongs to the merchant account that created it.
-- Matches the owner field in com.minishopify.model.Shop.
--
-- owner_id can be null because the live database already has shops created before accounts
-- existed. Those are given to the demo merchant below if that account exists.
--
-- If someone else merges a V3 migration before this one, rename this file to the next free
-- number (see CONTRIBUTING.md, "Changing the database schema").

alter table shops add column owner_id bigint;

alter table shops add constraint fk_shops_owner foreign key (owner_id) references user_accounts (id);

update shops
set owner_id = (select id from user_accounts where username = 'demo-merchant')
where owner_id is null;
