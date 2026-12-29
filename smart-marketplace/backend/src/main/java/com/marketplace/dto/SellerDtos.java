package com.marketplace.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public class SellerDtos {
    public record DashboardResponse(
        String shopName,
        String status,
        BigDecimal commissionRate,
        long activeProducts,
        long inactiveProducts,
        long unitsSold,
        BigDecimal grossSales,
        BigDecimal commissions,
        BigDecimal netSales,
        List<SalesPoint> sales,
        List<SaleResponse> recentSales,
        List<ProductResponse> products
    ) {}

    public record SalesPoint(String date, BigDecimal total) {}

    public record SaleResponse(
        Long orderId,
        String productName,
        int quantity,
        BigDecimal unitPrice,
        BigDecimal subtotal,
        String currency,
        String status,
        Instant createdAt
    ) {}

    public record ProductResponse(
        Long id,
        String name,
        String category,
        BigDecimal price,
        String currency,
        int quantity,
        boolean active,
        Instant createdAt
    ) {}
}
