package com.marketplace.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class ProductSalesAnalyticsDtos {
    private ProductSalesAnalyticsDtos() {
    }

    public record Summary(
        long totalProductsSold,
        BigDecimal totalRevenue,
        long totalOrders,
        BigDecimal averageOrderValue,
        long purchasingCustomers,
        long distinctProducts
    ) {
    }

    public record TrendPoint(String date, BigDecimal revenue, long quantitySold) {
    }

    public record ProductMetric(
        long productId,
        String productName,
        String imageUrl,
        Long categoryId,
        String categoryName,
        Long sellerId,
        String sellerName,
        long quantitySold,
        BigDecimal revenue,
        long orderCount,
        BigDecimal salesShare
    ) {
    }

    public record CategoryMetric(
        long categoryId,
        String categoryName,
        long quantitySold,
        BigDecimal revenue,
        long orderCount
    ) {
    }

    public record SellerMetric(
        long sellerId,
        String sellerName,
        long quantitySold,
        BigDecimal revenue,
        long orderCount,
        long distinctProducts
    ) {
    }

    public record StatusMetric(String status, long orderCount) {
    }

    public record PurchaseRow(
        long orderItemId,
        long orderId,
        long productId,
        String productName,
        String imageUrl,
        String categoryName,
        String customerName,
        String customerEmail,
        String sellerName,
        long quantity,
        BigDecimal unitPrice,
        BigDecimal totalAmount,
        String currency,
        LocalDateTime purchasedAt,
        String orderStatus,
        String paymentStatus
    ) {
    }

    public record FilterOption(long id, String name) {
    }

    public record Page<T>(List<T> items, int page, int size, long totalItems, int totalPages) {
    }

    public record ProductSalesResponse(
        Summary summary,
        List<TrendPoint> salesTrend,
        List<ProductMetric> topProductsByQuantity,
        List<ProductMetric> topProductsByRevenue,
        Page<ProductMetric> bestSellers,
        List<CategoryMetric> salesByCategory,
        List<SellerMetric> salesBySeller,
        List<StatusMetric> orderStatusDistribution,
        Page<PurchaseRow> purchaseHistory,
        List<FilterOption> categories,
        List<FilterOption> sellers,
        String trendGranularity
    ) {
    }
}
