package com.marketplace.repository;

import com.marketplace.dto.ProductSalesAnalyticsDtos.CategoryMetric;
import com.marketplace.dto.ProductSalesAnalyticsDtos.FilterOption;
import com.marketplace.dto.ProductSalesAnalyticsDtos.ProductMetric;
import com.marketplace.dto.ProductSalesAnalyticsDtos.PurchaseRow;
import com.marketplace.dto.ProductSalesAnalyticsDtos.StatusMetric;
import com.marketplace.dto.ProductSalesAnalyticsDtos.Summary;
import com.marketplace.dto.ProductSalesAnalyticsDtos.TrendPoint;
import com.marketplace.dto.ProductSalesAnalyticsDtos.SellerMetric;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

@Repository
public class ProductSalesAnalyticsRepository {
    private static final String ORDER_ITEM_TABLES = """
        FROM orders o
        JOIN order_items oi ON oi.order_id = o.id
        JOIN products p ON p.id = oi.product_id
        JOIN categories c ON c.id = p.category_id
        JOIN seller_profiles sp ON sp.id = p.seller_id
        LEFT JOIN payments pay ON pay.id = (
            SELECT MAX(pay2.id) FROM payments pay2 WHERE pay2.order_id = o.id
        )
        """;
    private static final String SUCCESSFUL_SALE =
        "o.status IN ('PAID', 'SHIPPED', 'DELIVERED') AND (pay.id IS NULL OR pay.status = 'SUCCEEDED')";
    private static final DateTimeFormatter MONTH_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.ROOT);

    private final NamedParameterJdbcTemplate jdbc;

    public ProductSalesAnalyticsRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record Criteria(
        LocalDateTime from,
        LocalDateTime toExclusive,
        Long categoryId,
        Long sellerId,
        String search,
        String orderStatus,
        String paymentStatus
    ) {
    }

    public Summary summary(Criteria criteria) {
        String sql = """
            SELECT COALESCE(SUM(oi.quantity), 0) AS quantity_sold,
                   COALESCE(SUM(oi.unit_price * oi.quantity), 0) AS revenue,
                   COUNT(DISTINCT o.id) AS order_count,
                   COUNT(DISTINCT o.customer_id) AS customer_count,
                   COUNT(DISTINCT p.id) AS product_count
            """ + ORDER_ITEM_TABLES + " WHERE " + successfulWhere(criteria);
        return jdbc.queryForObject(sql, parameters(criteria), (rs, rowNum) -> {
            long orders = rs.getLong("order_count");
            BigDecimal revenue = rs.getBigDecimal("revenue");
            BigDecimal average = orders == 0 ? BigDecimal.ZERO
                : revenue.divide(BigDecimal.valueOf(orders), 2, java.math.RoundingMode.HALF_UP);
            return new Summary(
                rs.getLong("quantity_sold"),
                revenue,
                orders,
                average,
                rs.getLong("customer_count"),
                rs.getLong("product_count")
            );
        });
    }

    public List<ProductMetric> products(Criteria criteria, String sort, int limit, long offset) {
        String orderBy = "quantity".equals(sort)
            ? "quantity_sold DESC, revenue DESC, product_name ASC"
            : "revenue DESC, quantity_sold DESC, product_name ASC";
        String sql = """
            SELECT p.id AS product_id, p.name AS product_name, p.image_url AS image_url,
                   c.id AS category_id, c.name AS category_name,
                   sp.id AS seller_id, sp.shop_name AS seller_name,
                   SUM(oi.quantity) AS quantity_sold,
                   SUM(oi.unit_price * oi.quantity) AS revenue,
                   COUNT(DISTINCT o.id) AS order_count
            """ + ORDER_ITEM_TABLES + " WHERE " + successfulWhere(criteria)
            + " GROUP BY p.id, p.name, p.image_url, c.id, c.name, sp.id, sp.shop_name"
            + " ORDER BY " + orderBy + " LIMIT :limit OFFSET :offset";
        MapSqlParameterSource params = parameters(criteria)
            .addValue("limit", limit)
            .addValue("offset", offset);
        return jdbc.query(sql, params, this::mapProduct);
    }

    public long countProducts(Criteria criteria) {
        String sql = "SELECT COUNT(DISTINCT p.id) " + ORDER_ITEM_TABLES
            + " WHERE " + successfulWhere(criteria);
        Long count = jdbc.queryForObject(sql, parameters(criteria), Long.class);
        return count == null ? 0 : count;
    }

    public List<ProductMetric> topProducts(Criteria criteria, String sort, int limit) {
        return products(criteria, sort, limit, 0);
    }

    public List<CategoryMetric> salesByCategory(Criteria criteria) {
        String sql = """
            SELECT c.id AS category_id, c.name AS category_name,
                   SUM(oi.quantity) AS quantity_sold,
                   SUM(oi.unit_price * oi.quantity) AS revenue,
                   COUNT(DISTINCT o.id) AS order_count
            """ + ORDER_ITEM_TABLES + " WHERE " + successfulWhere(criteria)
            + " GROUP BY c.id, c.name ORDER BY revenue DESC, category_name ASC";
        return jdbc.query(sql, parameters(criteria), (rs, rowNum) -> new CategoryMetric(
            rs.getLong("category_id"),
            rs.getString("category_name"),
            rs.getLong("quantity_sold"),
            rs.getBigDecimal("revenue"),
            rs.getLong("order_count")
        ));
    }

    public List<SellerMetric> salesBySeller(Criteria criteria) {
        String sql = """
            SELECT sp.id AS seller_id, sp.shop_name AS seller_name,
                   SUM(oi.quantity) AS quantity_sold,
                   SUM(oi.unit_price * oi.quantity) AS revenue,
                   COUNT(DISTINCT o.id) AS order_count,
                   COUNT(DISTINCT p.id) AS product_count
            """ + ORDER_ITEM_TABLES + " WHERE " + successfulWhere(criteria)
            + " GROUP BY sp.id, sp.shop_name ORDER BY revenue DESC, seller_name ASC";
        return jdbc.query(sql, parameters(criteria), (rs, rowNum) -> new SellerMetric(
            rs.getLong("seller_id"),
            rs.getString("seller_name"),
            rs.getLong("quantity_sold"),
            rs.getBigDecimal("revenue"),
            rs.getLong("order_count"),
            rs.getLong("product_count")
        ));
    }

    public List<StatusMetric> orderStatusDistribution(Criteria criteria) {
        String sql = """
            SELECT o.status AS status, COUNT(DISTINCT o.id) AS order_count
            """ + ORDER_ITEM_TABLES + " WHERE " + filteredWhere(criteria, false)
            + " GROUP BY o.status ORDER BY order_count DESC, status ASC";
        return jdbc.query(sql, parameters(criteria), (rs, rowNum) ->
            new StatusMetric(rs.getString("status"), rs.getLong("order_count")));
    }

    public List<TrendPoint> salesTrend(Criteria criteria, boolean monthly) {
        String periodExpression = monthly
            ? "DATE_FORMAT(o.created_at, '%Y-%m-01')"
            : "CAST(o.created_at AS DATE)";
        String sql = "SELECT " + periodExpression + " AS sale_period, "
            + "SUM(oi.unit_price * oi.quantity) AS revenue, SUM(oi.quantity) AS quantity_sold "
            + ORDER_ITEM_TABLES + " WHERE " + successfulWhere(criteria)
            + " GROUP BY sale_period ORDER BY sale_period";
        return jdbc.query(sql, parameters(criteria), (rs, rowNum) -> new TrendPoint(
            mapPeriod(rs.getObject("sale_period"), monthly),
            rs.getBigDecimal("revenue"),
            rs.getLong("quantity_sold")
        ));
    }

    public PageResult<PurchaseRow> purchaseHistory(Criteria criteria, int page, int size) {
        String where = filteredWhere(criteria, true);
        MapSqlParameterSource params = parameters(criteria)
            .addValue("limit", size)
            .addValue("offset", (long) page * size);
        String from = ORDER_ITEM_TABLES + " JOIN users u ON u.id = o.customer_id";
        String countSql = "SELECT COUNT(*) " + from + " WHERE " + where;
        Long count = jdbc.queryForObject(countSql, params, Long.class);
        String sql = """
            SELECT oi.id AS order_item_id, o.id AS order_id, p.id AS product_id, p.name AS product_name,
                   p.image_url AS image_url, c.name AS category_name,
                   CONCAT(u.first_name, ' ', u.last_name) AS customer_name,
                   u.email AS customer_email, sp.shop_name AS seller_name,
                   oi.quantity AS quantity, oi.unit_price AS unit_price,
                   oi.unit_price * oi.quantity AS total_amount,
                   o.currency AS currency, o.created_at AS purchased_at,
                   o.status AS order_status, pay.status AS payment_status
            """ + from + " WHERE " + where
            + " ORDER BY o.created_at DESC, o.id DESC, oi.id DESC LIMIT :limit OFFSET :offset";
        List<PurchaseRow> rows = jdbc.query(sql, params, (rs, rowNum) -> new PurchaseRow(
            rs.getLong("order_item_id"),
            rs.getLong("order_id"),
            rs.getLong("product_id"),
            rs.getString("product_name"),
            rs.getString("image_url"),
            rs.getString("category_name"),
            rs.getString("customer_name"),
            rs.getString("customer_email"),
            rs.getString("seller_name"),
            rs.getLong("quantity"),
            rs.getBigDecimal("unit_price"),
            rs.getBigDecimal("total_amount"),
            rs.getString("currency"),
            rs.getTimestamp("purchased_at").toLocalDateTime(),
            rs.getString("order_status"),
            rs.getString("payment_status")
        ));
        return new PageResult<>(rows, count == null ? 0 : count);
    }

    public List<FilterOption> categories() {
        return jdbc.query("SELECT id, name FROM categories ORDER BY name",
            (rs, rowNum) -> new FilterOption(rs.getLong("id"), rs.getString("name")));
    }

    public List<FilterOption> sellers() {
        return jdbc.query("SELECT id, shop_name AS name FROM seller_profiles ORDER BY shop_name",
            (rs, rowNum) -> new FilterOption(rs.getLong("id"), rs.getString("name")));
    }

    public record PageResult<T>(List<T> items, long totalItems) {
    }

    private ProductMetric mapProduct(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        return new ProductMetric(
            rs.getLong("product_id"),
            rs.getString("product_name"),
            rs.getString("image_url"),
            rs.getLong("category_id"),
            rs.getString("category_name"),
            rs.getLong("seller_id"),
            rs.getString("seller_name"),
            rs.getLong("quantity_sold"),
            rs.getBigDecimal("revenue"),
            rs.getLong("order_count"),
            BigDecimal.ZERO
        );
    }

    private String successfulWhere(Criteria criteria) {
        return filteredWhere(criteria, false)
            + " AND " + SUCCESSFUL_SALE;
    }

    private String filteredWhere(Criteria criteria, boolean statusFilters) {
        StringBuilder where = new StringBuilder("o.created_at >= :from AND o.created_at < :to");
        if (criteria.categoryId() != null) {
            where.append(" AND c.id = :categoryId");
        }
        if (criteria.sellerId() != null) {
            where.append(" AND sp.id = :sellerId");
        }
        if (criteria.search() != null && !criteria.search().isBlank()) {
            where.append(" AND LOWER(p.name) LIKE :search");
        }
        if (statusFilters && criteria.orderStatus() != null) {
            where.append(" AND o.status = :orderStatus");
        }
        if (statusFilters && criteria.paymentStatus() != null) {
            where.append(" AND pay.status = :paymentStatus");
        }
        return where.toString();
    }

    private MapSqlParameterSource parameters(Criteria criteria) {
        MapSqlParameterSource params = new MapSqlParameterSource()
            .addValue("from", Timestamp.valueOf(criteria.from()))
            .addValue("to", Timestamp.valueOf(criteria.toExclusive()));
        if (criteria.categoryId() != null) {
            params.addValue("categoryId", criteria.categoryId());
        }
        if (criteria.sellerId() != null) {
            params.addValue("sellerId", criteria.sellerId());
        }
        if (criteria.search() != null && !criteria.search().isBlank()) {
            params.addValue("search", "%" + criteria.search().toLowerCase(Locale.ROOT) + "%");
        }
        if (criteria.orderStatus() != null) {
            params.addValue("orderStatus", criteria.orderStatus());
        }
        if (criteria.paymentStatus() != null) {
            params.addValue("paymentStatus", criteria.paymentStatus());
        }
        return params;
    }

    private String mapPeriod(Object value, boolean monthly) {
        if (value instanceof java.sql.Date date) {
            return date.toLocalDate().toString();
        }
        if (value instanceof LocalDate date) {
            return date.toString();
        }
        String text = value.toString();
        if (!monthly) {
            return text.substring(0, 10);
        }
        return LocalDate.parse(text, MONTH_FORMAT).toString();
    }
}
