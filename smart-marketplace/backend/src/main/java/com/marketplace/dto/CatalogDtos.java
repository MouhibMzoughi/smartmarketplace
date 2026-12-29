package com.marketplace.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;

public class CatalogDtos {
    public record CategoryRequest(
        @NotBlank String name,
        @NotBlank String slug,
        Long parentId
    ) {}

    public record ProductRequest(
        @NotBlank String name,
        String description,
        @NotNull @Positive BigDecimal price,
        @NotBlank String currency,
        String imageUrl,
        @NotNull Long categoryId,
        @PositiveOrZero Integer quantity
    ) {}

    public record ProductResponse(
        Long id,
        String name,
        String description,
        BigDecimal price,
        String currency,
        String imageUrl,
        boolean active,
        String category,
        String shopName,
        int quantity
    ) {}
}
