package com.marketplace.controller;

import com.marketplace.dto.OrderDtos;
import com.marketplace.service.CheckoutService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class OrderController {
    private final CheckoutService checkoutService;

    public OrderController(CheckoutService checkoutService) {
        this.checkoutService = checkoutService;
    }

    @PostMapping("/checkout")
    @ResponseStatus(HttpStatus.CREATED)
    public OrderDtos.CheckoutResponse checkout(
        Authentication authentication,
        @RequestBody(required = false) @Valid OrderDtos.CheckoutRequest request
    ) {
        OrderDtos.CheckoutRequest checkoutRequest = request == null
            ? new OrderDtos.CheckoutRequest(null, null, null)
            : request;
        return checkoutService.checkout(authentication.getName(), checkoutRequest);
    }

    @GetMapping("/orders")
    public List<OrderDtos.OrderResponse> listOrders(Authentication authentication) {
        return checkoutService.listOrders(authentication.getName());
    }

    @GetMapping("/orders/{orderId}")
    public OrderDtos.OrderResponse getOrder(Authentication authentication, @PathVariable Long orderId) {
        return checkoutService.getOrder(authentication.getName(), orderId);
    }

    @PostMapping("/payments/webhook")
    public OrderDtos.PaymentWebhookResponse webhook(
        @RequestHeader(value = "X-Payment-Webhook-Secret", required = false) String secret,
        @Valid @RequestBody OrderDtos.PaymentWebhookRequest request
    ) {
        return checkoutService.processWebhook(secret, request);
    }

    @PostMapping("/payments/demo/{providerReference}/succeed")
    public OrderDtos.PaymentWebhookResponse demoSucceed(@PathVariable String providerReference) {
        return checkoutService.processDemoPayment(providerReference);
    }
}
