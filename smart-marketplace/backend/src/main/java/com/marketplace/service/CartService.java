package com.marketplace.service;

import com.marketplace.dto.CartDtos;
import com.marketplace.entity.Cart;
import com.marketplace.entity.CartItem;
import com.marketplace.entity.Inventory;
import com.marketplace.entity.Product;
import com.marketplace.entity.User;
import com.marketplace.repository.CartItemRepository;
import com.marketplace.repository.CartRepository;
import com.marketplace.repository.InventoryRepository;
import com.marketplace.repository.ProductRepository;
import com.marketplace.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Service
public class CartService {
    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final InventoryRepository inventoryRepository;

    public CartService(
        CartRepository cartRepository,
        CartItemRepository cartItemRepository,
        UserRepository userRepository,
        ProductRepository productRepository,
        InventoryRepository inventoryRepository
    ) {
        this.cartRepository = cartRepository;
        this.cartItemRepository = cartItemRepository;
        this.userRepository = userRepository;
        this.productRepository = productRepository;
        this.inventoryRepository = inventoryRepository;
    }

    @Transactional(readOnly = true)
    public CartDtos.CartResponse getCart(String email) {
        return toResponse(getOrCreateCart(email));
    }

    @Transactional
    public CartDtos.CartResponse addItem(String email, CartDtos.AddItemRequest request) {
        Cart cart = getOrCreateCart(email);
        Product product = productRepository.findById(request.productId())
            .filter(Product::isActive)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
        int available = getAvailableQuantityForUpdate(product);

        CartItem item = cartItemRepository.findByCartAndProduct(cart, product).orElse(null);
        int quantity = item == null ? request.quantity() : item.getQuantity() + request.quantity();
        validateAvailability(product, quantity, available);

        if (item == null) {
            item = new CartItem();
            item.setCart(cart);
            item.setProduct(product);
            cart.getItems().add(item);
        }
        item.setQuantity(quantity);
        cartItemRepository.save(item);
        cartRepository.save(cart);
        return toResponse(cart);
    }

    @Transactional
    public CartDtos.CartResponse updateItem(String email, Long productId, CartDtos.UpdateItemRequest request) {
        Cart cart = getOrCreateCart(email);
        Product product = productRepository.findById(productId)
            .filter(Product::isActive)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
        CartItem item = cartItemRepository.findByCartAndProduct(cart, product)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cart item not found"));
        int available = getAvailableQuantityForUpdate(product);
        validateAvailability(product, request.quantity(), available);
        item.setQuantity(request.quantity());
        cartItemRepository.save(item);
        return toResponse(cart);
    }

    @Transactional
    public CartDtos.CartResponse removeItem(String email, Long productId) {
        Cart cart = getOrCreateCart(email);
        Product product = productRepository.findById(productId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
        CartItem item = cartItemRepository.findByCartAndProduct(cart, product)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cart item not found"));
        cart.getItems().remove(item);
        cartItemRepository.delete(item);
        return toResponse(cart);
    }

    @Transactional
    public CartDtos.CartResponse clearCart(String email) {
        Cart cart = getOrCreateCart(email);
        cartItemRepository.deleteAll(cart.getItems());
        cart.getItems().clear();
        cartRepository.save(cart);
        return toResponse(cart);
    }

    private Cart getOrCreateCart(String email) {
        User user = userRepository.findByEmailIgnoreCase(email)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        if (user.getRole() != User.Role.CUSTOMER) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only customers can use a shopping cart");
        }
        return cartRepository.findByUser(user).orElseGet(() -> {
            Cart cart = new Cart();
            cart.setUser(user);
            return cartRepository.save(cart);
        });
    }

    private int getAvailableQuantity(Product product) {
        return inventoryRepository.findById(product.getId())
            .map(Inventory::getQuantity)
            .orElse(0);
    }

    private int getAvailableQuantityForUpdate(Product product) {
        return inventoryRepository.findByProductIdForUpdate(product.getId())
            .or(() -> inventoryRepository.findById(product.getId()))
            .map(Inventory::getQuantity)
            .orElse(0);
    }


    private void validateAvailability(Product product, int quantity, int available) {
        if (quantity > available) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Insufficient inventory for " + product.getName() + ". Available: " + available
            );
        }
    }

    private CartDtos.CartResponse toResponse(Cart cart) {
        List<CartDtos.CartItemResponse> itemResponses = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        String currency = "EUR";
        int itemCount = 0;

        for (CartItem item : cart.getItems()) {
            Product product = item.getProduct();
            int available = getAvailableQuantity(product);
            BigDecimal subtotal = product.getPrice().multiply(BigDecimal.valueOf(item.getQuantity()));
            total = total.add(subtotal);
            itemCount += item.getQuantity();
            currency = product.getCurrency();
            itemResponses.add(new CartDtos.CartItemResponse(
                product.getId(),
                product.getName(),
                product.getImageUrl(),
                product.getPrice(),
                product.getCurrency(),
                item.getQuantity(),
                available,
                subtotal
            ));
        }
        return new CartDtos.CartResponse(cart.getId(), itemResponses, total, currency, itemCount);
    }
}
