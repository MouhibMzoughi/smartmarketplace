CREATE OR REPLACE VIEW vw_product_sales_fact AS
SELECT
    oi.id AS order_item_id,
    o.id AS order_id,
    o.created_at AS purchased_at,
    o.status AS order_status,
    pay.status AS payment_status,
    CASE
        WHEN o.status IN ('PAID', 'SHIPPED', 'DELIVERED')
             AND (pay.id IS NULL OR pay.status = 'SUCCEEDED')
        THEN 1
        ELSE 0
    END AS is_successful_sale,
    o.customer_id AS customer_id,
    CONCAT(u.first_name, ' ', u.last_name) AS customer_name,
    u.email AS customer_email,
    p.id AS product_id,
    p.name AS product_name,
    p.image_url AS product_image_url,
    c.id AS category_id,
    c.name AS category_name,
    sp.id AS seller_id,
    sp.shop_name AS seller_name,
    oi.quantity AS quantity,
    oi.unit_price AS unit_price_at_purchase,
    oi.unit_price * oi.quantity AS line_revenue,
    o.currency AS currency
FROM order_items oi
JOIN orders o ON o.id = oi.order_id
JOIN users u ON u.id = o.customer_id
JOIN products p ON p.id = oi.product_id
JOIN categories c ON c.id = p.category_id
JOIN seller_profiles sp ON sp.id = p.seller_id
LEFT JOIN payments pay ON pay.id = (
    SELECT MAX(pay2.id)
    FROM payments pay2
    WHERE pay2.order_id = o.id
);
