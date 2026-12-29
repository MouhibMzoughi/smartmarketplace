package com.marketplace.service;

import com.marketplace.entity.User;
import com.marketplace.entity.SellerProfile;
import com.marketplace.repository.CommissionRepository;
import com.marketplace.repository.InventoryRepository;
import com.marketplace.repository.OrderItemRepository;
import com.marketplace.repository.ProductRepository;
import com.marketplace.repository.SellerProfileRepository;
import com.marketplace.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SellerServiceTest {
    @Mock UserRepository userRepository;
    @Mock SellerProfileRepository sellerRepository;
    @Mock ProductRepository productRepository;
    @Mock InventoryRepository inventoryRepository;
    @Mock OrderItemRepository orderItemRepository;
    @Mock CommissionRepository commissionRepository;

    @Test
    void dashboardRejectsNonSellerUsers() {
        User customer = new User();
        customer.setRole(User.Role.CUSTOMER);
        when(userRepository.findByEmailIgnoreCase("customer@example.com")).thenReturn(Optional.of(customer));
        SellerService service = new SellerService(
            userRepository,
            sellerRepository,
            productRepository,
            inventoryRepository,
            orderItemRepository,
            commissionRepository
        );

        ResponseStatusException exception = assertThrows(
            ResponseStatusException.class,
            () -> service.getDashboard("customer@example.com")
        );

        assertEquals(403, exception.getStatusCode().value());
        verifyNoInteractions(sellerRepository, productRepository, inventoryRepository, orderItemRepository, commissionRepository);
    }

    @Test
    void dashboardRejectsSuspendedSellerAccounts() {
        User sellerUser = new User();
        sellerUser.setRole(User.Role.SELLER);
        SellerProfile seller = new SellerProfile();
        seller.setUser(sellerUser);
        seller.setStatus(SellerProfile.Status.SUSPENDED);
        when(userRepository.findByEmailIgnoreCase("seller@example.com")).thenReturn(Optional.of(sellerUser));
        when(sellerRepository.findByUser(sellerUser)).thenReturn(Optional.of(seller));
        SellerService service = new SellerService(
            userRepository,
            sellerRepository,
            productRepository,
            inventoryRepository,
            orderItemRepository,
            commissionRepository
        );

        ResponseStatusException exception = assertThrows(
            ResponseStatusException.class,
            () -> service.getDashboard("seller@example.com")
        );

        assertEquals(403, exception.getStatusCode().value());
        verifyNoInteractions(productRepository, inventoryRepository, orderItemRepository, commissionRepository);
    }
}
