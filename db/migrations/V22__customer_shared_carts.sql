-- Consolidate each customer's branch-specific carts into one shared cart.
ALTER TABLE cart_items
    ADD COLUMN branch_id UUID;

UPDATE cart_items item
SET branch_id = cart.branch_id
FROM carts cart
WHERE item.cart_id = cart.id;

ALTER TABLE cart_items
    ALTER COLUMN branch_id SET NOT NULL,
    ADD CONSTRAINT fk_cart_items_branch
        FOREIGN KEY (branch_id) REFERENCES branches(id);

ALTER TABLE cart_items
    DROP CONSTRAINT uk_cart_items_cart_product;

WITH ranked_carts AS (
    SELECT id,
           first_value(id) OVER (
               PARTITION BY user_id
               ORDER BY created_at, id
           ) AS primary_id
    FROM carts
)
UPDATE cart_items item
SET cart_id = ranked_carts.primary_id
FROM ranked_carts
WHERE item.cart_id = ranked_carts.id
  AND ranked_carts.id <> ranked_carts.primary_id;

WITH ranked_carts AS (
    SELECT id,
           first_value(id) OVER (
               PARTITION BY user_id
               ORDER BY created_at, id
           ) AS primary_id
    FROM carts
)
DELETE FROM carts cart
USING ranked_carts
WHERE cart.id = ranked_carts.id
  AND ranked_carts.id <> ranked_carts.primary_id;

ALTER TABLE carts
    DROP CONSTRAINT uk_carts_user_branch,
    DROP COLUMN branch_id,
    ADD CONSTRAINT uk_carts_user UNIQUE (user_id);

ALTER TABLE cart_items
    ADD CONSTRAINT uk_cart_items_cart_branch_product
        UNIQUE (cart_id, branch_id, product_id);
