package com.marketplace.controller;

import com.marketplace.dto.CartDtos;
import com.marketplace.service.CartService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/cart")
public class CartController {
    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    @GetMapping
    public CartDtos.CartResponse getCart(Authentication authentication) {
        return cartService.getCart(authentication.getName());
    }

    @PostMapping("/items")
    @ResponseStatus(HttpStatus.CREATED)
    public CartDtos.CartResponse addItem(
        Authentication authentication,
        @Valid @RequestBody CartDtos.AddItemRequest request
    ) {
        return cartService.addItem(authentication.getName(), request);
    }

    @PutMapping("/items/{productId}")
    public CartDtos.CartResponse updateItem(
        Authentication authentication,
        @PathVariable Long productId,
        @Valid @RequestBody CartDtos.UpdateItemRequest request
    ) {
        return cartService.updateItem(authentication.getName(), productId, request);
    }

    @DeleteMapping("/items/{productId}")
    public CartDtos.CartResponse removeItem(Authentication authentication, @PathVariable Long productId) {
        return cartService.removeItem(authentication.getName(), productId);
    }

    @DeleteMapping
    public CartDtos.CartResponse clearCart(Authentication authentication) {
        return cartService.clearCart(authentication.getName());
    }
}
