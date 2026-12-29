package com.marketplace.controller;

import com.marketplace.dto.SellerDtos;
import com.marketplace.service.SellerService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/seller")
@PreAuthorize("hasRole('SELLER')")
public class SellerController {
    private final SellerService sellerService;

    public SellerController(SellerService sellerService) {
        this.sellerService = sellerService;
    }

    @GetMapping("/dashboard")
    public SellerDtos.DashboardResponse dashboard(Authentication authentication) {
        return sellerService.getDashboard(authentication.getName());
    }

    @GetMapping("/products")
    public List<SellerDtos.ProductResponse> products(Authentication authentication) {
        return sellerService.getProducts(authentication.getName());
    }
}
