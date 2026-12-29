package com.marketplace.service;

import com.marketplace.dto.ProductSalesAnalyticsDtos.CategoryMetric;
import com.marketplace.dto.ProductSalesAnalyticsDtos.FilterOption;
import com.marketplace.dto.ProductSalesAnalyticsDtos.Page;
import com.marketplace.dto.ProductSalesAnalyticsDtos.ProductMetric;
import com.marketplace.dto.ProductSalesAnalyticsDtos.ProductSalesResponse;
import com.marketplace.dto.ProductSalesAnalyticsDtos.PurchaseRow;
import com.marketplace.dto.ProductSalesAnalyticsDtos.SellerMetric;
import com.marketplace.dto.ProductSalesAnalyticsDtos.StatusMetric;
import com.marketplace.dto.ProductSalesAnalyticsDtos.Summary;
import com.marketplace.dto.ProductSalesAnalyticsDtos.TrendPoint;
import com.marketplace.entity.Order;
import com.marketplace.entity.Payment;
import com.marketplace.repository.ProductSalesAnalyticsRepository;
import com.marketplace.repository.ProductSalesAnalyticsRepository.Criteria;
import com.marketplace.repository.ProductSalesAnalyticsRepository.PageResult;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;

@Service
public class ProductSalesAnalyticsService {
    private static final BigDecimal PERCENT = BigDecimal.valueOf(100);
    private final ProductSalesAnalyticsRepository repository;

    public ProductSalesAnalyticsService(ProductSalesAnalyticsRepository repository) {
        this.repository = repository;
    }

    public ProductSalesResponse getProductSales(
        LocalDate fromDate,
        LocalDate toDate,
        Long categoryId,
        Long sellerId,
        String search,
        String sortBy,
        int bestSellersPage,
        int bestSellersSize,
        int historyPage,
        int historySize,
        String orderStatus,
        String paymentStatus
    ) {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        LocalDate from = fromDate == null ? today.minusDays(6) : fromDate;
        LocalDate to = toDate == null ? today : toDate;
        if (from.isAfter(to)) {
            throw badRequest("fromDate must be on or before toDate");
        }
        if (to.equals(LocalDate.MAX)) {
            throw badRequest("toDate is outside the supported range");
        }
        validatePositive(categoryId, "categoryId");
        validatePositive(sellerId, "sellerId");
        validatePage(bestSellersPage, bestSellersSize, "bestSellers");
        validatePage(historyPage, historySize, "history");

        String normalizedSort = normalizeSort(sortBy);
        String normalizedOrderStatus = normalizeOrderStatus(orderStatus);
        String normalizedPaymentStatus = normalizePaymentStatus(paymentStatus);
        String normalizedSearch = search == null ? null : search.trim();
        if (normalizedSearch != null && normalizedSearch.isEmpty()) {
            normalizedSearch = null;
        }
        if (normalizedSearch != null && normalizedSearch.length() > 100) {
            throw badRequest("search must be at most 100 characters");
        }

        Criteria criteria = new Criteria(
            from.atStartOfDay(),
            to.plusDays(1).atStartOfDay(),
            categoryId,
            sellerId,
            normalizedSearch,
            normalizedOrderStatus,
            normalizedPaymentStatus
        );
        Summary summary = repository.summary(criteria);
        long productOffset = (long) bestSellersPage * bestSellersSize;
        long bestSellerCount = repository.countProducts(criteria);
        List<ProductMetric> bestSellers = withSalesShare(
            repository.products(criteria, normalizedSort, bestSellersSize, productOffset),
            summary.totalRevenue()
        );
        List<ProductMetric> topByQuantity = withSalesShare(
            repository.topProducts(criteria, "quantity", 10), summary.totalRevenue()
        );
        List<ProductMetric> topByRevenue = withSalesShare(
            repository.topProducts(criteria, "revenue", 10), summary.totalRevenue()
        );

        PageResult<PurchaseRow> purchases = repository.purchaseHistory(
            criteria, historyPage, historySize
        );
        int bestSellerPages = pageCount(bestSellerCount, bestSellersSize);
        int historyPages = pageCount(purchases.totalItems(), historySize);
        boolean monthly = to.toEpochDay() - from.toEpochDay() > 90;

        return new ProductSalesResponse(
            summary,
            repository.salesTrend(criteria, monthly),
            topByQuantity,
            topByRevenue,
            new Page<>(bestSellers, bestSellersPage, bestSellersSize,
                bestSellerCount, bestSellerPages),
            repository.salesByCategory(criteria),
            repository.salesBySeller(criteria),
            repository.orderStatusDistribution(criteria),
            new Page<>(purchases.items(), historyPage, historySize,
                purchases.totalItems(), historyPages),
            repository.categories(),
            repository.sellers(),
            monthly ? "MONTH" : "DAY"
        );
    }

    private List<ProductMetric> withSalesShare(List<ProductMetric> products, BigDecimal totalRevenue) {
        if (totalRevenue.signum() <= 0) {
            return products;
        }
        return products.stream().map(product -> new ProductMetric(
            product.productId(),
            product.productName(),
            product.imageUrl(),
            product.categoryId(),
            product.categoryName(),
            product.sellerId(),
            product.sellerName(),
            product.quantitySold(),
            product.revenue(),
            product.orderCount(),
            product.revenue().multiply(PERCENT).divide(totalRevenue, 2, RoundingMode.HALF_UP)
        )).toList();
    }

    private String normalizeSort(String sortBy) {
        if (sortBy == null || sortBy.isBlank()) {
            return "revenue";
        }
        String value = sortBy.trim().toLowerCase(Locale.ROOT);
        if (!"revenue".equals(value) && !"quantity".equals(value)) {
            throw badRequest("sortBy must be revenue or quantity");
        }
        return value;
    }

    private String normalizeOrderStatus(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        try {
            return Order.Status.valueOf(normalized).name();
        } catch (IllegalArgumentException exception) {
            throw badRequest("Invalid orderStatus");
        }
    }

    private String normalizePaymentStatus(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        try {
            return Payment.Status.valueOf(normalized).name();
        } catch (IllegalArgumentException exception) {
            throw badRequest("Invalid paymentStatus");
        }
    }

    private void validatePositive(Long value, String name) {
        if (value != null && value <= 0) {
            throw badRequest(name + " must be positive");
        }
    }

    private void validatePage(int page, int size, String name) {
        if (page < 0 || size < 1 || size > 100) {
            throw badRequest(name + " page must be non-negative and size must be between 1 and 100");
        }
    }

    private int pageCount(long totalItems, int size) {
        return totalItems == 0 ? 0 : (int) ((totalItems + size - 1) / size);
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
