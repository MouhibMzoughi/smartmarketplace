package com.marketplace.service;

import com.marketplace.dto.CatalogDtos;
import com.marketplace.entity.SellerProfile;
import com.marketplace.entity.User;
import com.marketplace.repository.CategoryRepository;
import com.marketplace.repository.InventoryRepository;
import com.marketplace.repository.ProductRepository;
import com.marketplace.repository.SellerProfileRepository;
import com.marketplace.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CatalogServiceTest {
    @Mock ProductRepository productRepository;
    @Mock InventoryRepository inventoryRepository;
    @Mock CategoryRepository categoryRepository;
    @Mock SellerProfileRepository sellerRepository;
    @Mock UserRepository userRepository;

    @Test
    void suspendedSellerCannotPublishNewProduct() {
        User user = new User();
        user.setRole(User.Role.SELLER);
        SellerProfile seller = new SellerProfile();
        seller.setUser(user);
        seller.setStatus(SellerProfile.Status.SUSPENDED);
        when(userRepository.findByEmailIgnoreCase("seller@example.com")).thenReturn(Optional.of(user));
        when(sellerRepository.findByUser(user)).thenReturn(Optional.of(seller));
        CatalogService service = new CatalogService(
            productRepository,
            inventoryRepository,
            categoryRepository,
            sellerRepository,
            userRepository
        );

        ResponseStatusException exception = assertThrows(
            ResponseStatusException.class,
            () -> service.createProduct(
                "seller@example.com",
                new CatalogDtos.ProductRequest("Product", null, BigDecimal.ONE, "EUR", null, 1L, 0)
            )
        );

        assertEquals(403, exception.getStatusCode().value());
        verifyNoInteractions(categoryRepository, productRepository, inventoryRepository);
    }
}
