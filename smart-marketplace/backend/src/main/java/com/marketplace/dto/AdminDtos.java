package com.marketplace.dto;

import com.marketplace.entity.SellerProfile;
import com.marketplace.entity.User;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public class AdminDtos {
    public record DashboardResponse(
        long paidOrders,
        long pendingOrders,
        long activeProducts,
        long activeSellers,
        BigDecimal revenue,
        List<SalesPoint> sales,
        List<RecentOrder> recentOrders,
        List<RecentProduct> recentProducts
    ) {}

    public record SalesPoint(
        String date,
        BigDecimal revenue,
        long orders
    ) {}

    public record RecentOrder(
        Long id,
        String customerEmail,
        String status,
        BigDecimal total,
        String currency,
        Instant createdAt,
        int itemCount
    ) {}

    public record RecentProduct(
        Long id,
        String name,
        String category,
        String shopName,
        BigDecimal price,
        String currency,
        int quantity,
        boolean active,
        Instant createdAt
    ) {}

    public record AdminProductResponse(
        Long id,
        Long sellerId,
        String name,
        String category,
        String shopName,
        String sellerStatus,
        BigDecimal price,
        String currency,
        int quantity,
        boolean active,
        Instant createdAt
    ) {}

    public record AdminSellerResponse(
        Long id,
        String email,
        String firstName,
        String lastName,
        String shopName,
        String status,
        Instant createdAt
    ) {}

    public record SellerStatusRequest(@NotNull SellerProfile.Status status) {}

    public record ProductStatusRequest(@NotNull Boolean active) {}

    public record UserResponse(
        Long id,
        String email,
        String firstName,
        String lastName,
        String role,
        boolean enabled,
        boolean mainAdmin,
        String sellerStatus,
        Instant createdAt
    ) {}

    public record CreateUserRequest(
        @Email @NotBlank String email,
        @NotBlank @Size(min = 8, max = 100) String password,
        @NotBlank @Size(max = 100) String firstName,
        @NotBlank @Size(max = 100) String lastName,
        @NotNull User.Role role,
        String shopName
    ) {}

    public record ChangeRoleRequest(@NotNull User.Role role) {}

    public record ChangeStatusRequest(@NotNull Boolean enabled) {}
}
