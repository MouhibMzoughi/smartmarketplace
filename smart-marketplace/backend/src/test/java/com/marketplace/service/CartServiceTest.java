package com.marketplace.service;

import com.marketplace.dto.CartDtos;
import com.marketplace.entity.Cart;
import com.marketplace.entity.Inventory;
import com.marketplace.entity.Product;
import com.marketplace.entity.User;
import com.marketplace.repository.CartItemRepository;
import com.marketplace.repository.CartRepository;
import com.marketplace.repository.InventoryRepository;
import com.marketplace.repository.ProductRepository;
import com.marketplace.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CartServiceTest {
    @Mock CartRepository cartRepository;
    @Mock CartItemRepository cartItemRepository;
    @Mock UserRepository userRepository;
    @Mock ProductRepository productRepository;
    @Mock InventoryRepository inventoryRepository;

    private CartService service;
    private User user;
    private Cart cart;
    private Product product;
    private Inventory inventory;

    @BeforeEach
    void setUp() {
        service = new CartService(cartRepository, cartItemRepository, userRepository, productRepository, inventoryRepository);
        user = new User();
        user.setId(1L);
        user.setEmail("customer@example.com");
        user.setRole(User.Role.CUSTOMER);
        cart = new Cart();
        cart.setId(10L);
        cart.setUser(user);
        product = new Product();
        product.setId(20L);
        product.setName("Phone");
        product.setPrice(new BigDecimal("299.99"));
        product.setCurrency("EUR");
        inventory = new Inventory();
        inventory.setProduct(product);
        inventory.setQuantity(5);

        when(userRepository.findByEmailIgnoreCase("customer@example.com")).thenReturn(Optional.of(user));
        when(cartRepository.findByUser(user)).thenReturn(Optional.of(cart));
    }

    @Test
    void addItemCalculatesSubtotalAndTotal() {
        when(productRepository.findById(20L)).thenReturn(Optional.of(product));
        when(inventoryRepository.findById(20L)).thenReturn(Optional.of(inventory));
        when(cartItemRepository.findByCartAndProduct(cart, product)).thenReturn(Optional.empty());

        CartDtos.CartResponse response = service.addItem(
            "customer@example.com",
            new CartDtos.AddItemRequest(20L, 2)
        );

        assertEquals(1, response.items().size());
        assertEquals(599.98, response.total().doubleValue());
        assertEquals(2, response.itemCount());
    }

    @Test
    void addItemRejectsInsufficientInventory() {
        inventory.setQuantity(1);
        when(productRepository.findById(20L)).thenReturn(Optional.of(product));
        when(inventoryRepository.findById(20L)).thenReturn(Optional.of(inventory));
        when(cartItemRepository.findByCartAndProduct(cart, product)).thenReturn(Optional.empty());

        assertThrows(ResponseStatusException.class, () ->
            service.addItem("customer@example.com", new CartDtos.AddItemRequest(20L, 2))
        );
    }
}
