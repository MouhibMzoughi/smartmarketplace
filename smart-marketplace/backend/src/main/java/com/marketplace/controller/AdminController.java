package com.marketplace.controller;

import com.marketplace.dto.AdminDtos;
import com.marketplace.dto.ProductSalesAnalyticsDtos;
import com.marketplace.service.AdminService;
import com.marketplace.service.ProductSalesAnalyticsService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.ResponseStatus;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {
    private final AdminService adminService;
    private final ProductSalesAnalyticsService productSalesAnalyticsService;

    public AdminController(
        AdminService adminService,
        ProductSalesAnalyticsService productSalesAnalyticsService
    ) {
        this.adminService = adminService;
        this.productSalesAnalyticsService = productSalesAnalyticsService;
    }

    @GetMapping("/dashboard")
    public AdminDtos.DashboardResponse dashboard() {
        return adminService.getDashboard();
    }

    @GetMapping("/analytics/product-sales")
    public ProductSalesAnalyticsDtos.ProductSalesResponse productSalesAnalytics(
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
        @RequestParam(required = false) Long categoryId,
        @RequestParam(required = false) Long sellerId,
        @RequestParam(required = false) String search,
        @RequestParam(required = false) String sortBy,
        @RequestParam(defaultValue = "0") int bestSellersPage,
        @RequestParam(defaultValue = "10") int bestSellersSize,
        @RequestParam(defaultValue = "0") int historyPage,
        @RequestParam(defaultValue = "20") int historySize,
        @RequestParam(required = false) String orderStatus,
        @RequestParam(required = false) String paymentStatus
    ) {
        return productSalesAnalyticsService.getProductSales(
            fromDate, toDate, categoryId, sellerId, search, sortBy,
            bestSellersPage, bestSellersSize, historyPage, historySize,
            orderStatus, paymentStatus
        );
    }

    @GetMapping("/products")
    public List<AdminDtos.AdminProductResponse> products() {
        return adminService.listProducts();
    }

    @GetMapping("/sellers")
    public List<AdminDtos.AdminSellerResponse> sellers() {
        return adminService.listSellers();
    }

    @PatchMapping("/sellers/{id}/status")
    public AdminDtos.AdminSellerResponse updateSellerStatus(
        Authentication authentication,
        @PathVariable Long id,
        @Valid @RequestBody AdminDtos.SellerStatusRequest request
    ) {
        return adminService.updateSellerStatus(authentication.getName(), id, request.status());
    }

    @PatchMapping("/products/{id}/status")
    public AdminDtos.AdminProductResponse updateProductStatus(
        @PathVariable Long id,
        @Valid @RequestBody AdminDtos.ProductStatusRequest request
    ) {
        return adminService.updateProductStatus(id, request.active());
    }

    @GetMapping("/users")
    public List<AdminDtos.UserResponse> users(
        @RequestParam(required = false) String search,
        @RequestParam(required = false) String role
    ) {
        return adminService.listUsers(search, role);
    }

    @PostMapping("/users")
    @ResponseStatus(HttpStatus.CREATED)
    public AdminDtos.UserResponse createUser(
        Authentication authentication,
        @Valid @RequestBody AdminDtos.CreateUserRequest request
    ) {
        return adminService.createUser(authentication.getName(), request);
    }

    @PatchMapping("/users/{id}/role")
    public AdminDtos.UserResponse changeUserRole(
        Authentication authentication,
        @PathVariable Long id,
        @Valid @RequestBody AdminDtos.ChangeRoleRequest request
    ) {
        return adminService.changeUserRole(authentication.getName(), id, request.role());
    }

    @PatchMapping("/users/{id}/status")
    public AdminDtos.UserResponse changeUserStatus(
        Authentication authentication,
        @PathVariable Long id,
        @Valid @RequestBody AdminDtos.ChangeStatusRequest request
    ) {
        return adminService.changeUserStatus(authentication.getName(), id, request.enabled());
    }
}
