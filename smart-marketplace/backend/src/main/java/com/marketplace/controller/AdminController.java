package com.marketplace.controller;

import com.marketplace.dto.AdminDtos;
import com.marketplace.service.AdminService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.core.Authentication;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {
    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/dashboard")
    public AdminDtos.DashboardResponse dashboard() {
        return adminService.getDashboard();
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
