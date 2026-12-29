package com.marketplace.repository;

import com.marketplace.entity.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest(properties = {
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "spring.flyway.enabled=false"
})
class CartRepositoryIntegrationTest {
    @Autowired UserRepository userRepository;
    @Autowired CartRepository cartRepository;
    @Autowired CartItemRepository cartItemRepository;
    @Autowired SellerProfileRepository sellerProfileRepository;
    @Autowired CategoryRepository categoryRepository;
    @Autowired ProductRepository productRepository;
    @Autowired UserAuditLogRepository userAuditLogRepository;

    @Test
    void cartAndItemsPersistForCustomer() {
        User customer = new User();
        customer.setEmail("cart@example.com");
        customer.setPasswordHash("hashed");
        customer.setFirstName("Cart");
        customer.setLastName("Customer");
        customer.setRole(User.Role.CUSTOMER);
        customer = userRepository.saveAndFlush(customer);

        Cart cart = new Cart();
        cart.setUser(customer);
        cart = cartRepository.saveAndFlush(cart);

        User sellerUser = new User();
        sellerUser.setEmail("seller@example.com");
        sellerUser.setPasswordHash("hashed");
        sellerUser.setFirstName("Seller");
        sellerUser.setLastName("User");
        sellerUser.setRole(User.Role.SELLER);
        sellerUser = userRepository.saveAndFlush(sellerUser);

        SellerProfile seller = new SellerProfile();
        seller.setUser(sellerUser);
        seller.setShopName("Test Shop");
        seller = sellerProfileRepository.saveAndFlush(seller);

        Category category = new Category();
        category.setName("Electronics");
        category.setSlug("electronics");
        category = categoryRepository.saveAndFlush(category);

        Product product = new Product();
        product.setSeller(seller);
        product.setCategory(category);
        product.setName("Phone");
        product.setPrice(new BigDecimal("299.99"));
        product = productRepository.saveAndFlush(product);

        CartItem item = new CartItem();
        item.setCart(cart);
        item.setProduct(product);
        item.setQuantity(2);
        cartItemRepository.saveAndFlush(item);

        assertTrue(cartRepository.findByUser(customer).isPresent());
        assertEquals(2, cartItemRepository.findByCartAndProduct(cart, product).orElseThrow().getQuantity());
    }

    @Test
    void userAuditLogPersistsForExistingUser() {
        User user = new User();
        user.setEmail("audit@example.com");
        user.setPasswordHash("hashed");
        user.setFirstName("Audit");
        user.setLastName("User");
        user = userRepository.saveAndFlush(user);

        UserAuditLog log = new UserAuditLog();
        log.setActorEmail("admin@example.com");
        log.setTargetUser(user);
        log.setAction("CHANGE_STATUS");
        log.setOldValue("true");
        log.setNewValue("false");

        UserAuditLog savedLog = userAuditLogRepository.saveAndFlush(log);

        assertEquals("admin@example.com", userAuditLogRepository.findById(savedLog.getId()).orElseThrow().getActorEmail());
        assertEquals(user.getId(), savedLog.getTargetUser().getId());
    }
}
