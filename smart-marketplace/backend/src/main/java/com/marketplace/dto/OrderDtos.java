package com.marketplace.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public class OrderDtos {
    public record CheckoutRequest(
        String campaignSource,
        String campaignMedium,
        String campaignName
    ) {}

    public record CheckoutResponse(
        Long orderId,
        String orderStatus,
        BigDecimal total,
        String currency,
        String paymentReference,
        String paymentStatus
    ) {}

    public record PaymentWebhookRequest(
        @NotBlank String providerReference,
        @NotBlank String status
    ) {}

    public record PaymentWebhookResponse(
        Long orderId,
        String orderStatus,
        String paymentStatus
    ) {}

    public record OrderItemResponse(
        Long productId,
        String productName,
        BigDecimal unitPrice,
        int quantity,
        BigDecimal subtotal
    ) {}

    public record OrderResponse(
        Long id,
        String status,
        BigDecimal total,
        String currency,
        Instant createdAt,
        List<OrderItemResponse> items
    ) {}
}
