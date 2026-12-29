package com.marketplace.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.List;

public class CartDtos {
    public record AddItemRequest(
        @NotNull Long productId,
        @Min(1) @Max(100) int quantity
    ) {}

    public record UpdateItemRequest(
        @Min(1) @Max(100) int quantity
    ) {}

    public record CartItemResponse(
        Long productId,
        String productName,
        String imageUrl,
        BigDecimal unitPrice,
        String currency,
        int quantity,
        int availableQuantity,
        BigDecimal subtotal
    ) {}

    public record CartResponse(
        Long cartId,
        List<CartItemResponse> items,
        BigDecimal total,
        String currency,
        int itemCount
    ) {}
}
