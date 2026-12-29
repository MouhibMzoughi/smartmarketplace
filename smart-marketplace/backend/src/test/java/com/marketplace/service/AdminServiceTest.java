package com.marketplace.service;

import com.marketplace.dto.AdminDtos;
import com.marketplace.entity.Product;
import com.marketplace.entity.SellerProfile;
import com.marketplace.entity.User;
import com.marketplace.repository.InventoryRepository;
import com.marketplace.repository.OrderRepository;
import com.marketplace.repository.ProductRepository;
import com.marketplace.repository.SellerProfileRepository;
import com.marketplace.repository.UserRepository;
import com.marketplace.repository.UserAuditLogRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminServiceTest {
    @Mock OrderRepository orderRepository;
    @Mock ProductRepository productRepository;
    @Mock InventoryRepository inventoryRepository;
    @Mock SellerProfileRepository sellerRepository;
    @Mock UserRepository userRepository;
    @Mock UserAuditLogRepository auditLogRepository;
    @Mock PasswordEncoder passwordEncoder;

    private AdminService createService() {
        return new AdminService(orderRepository, productRepository, inventoryRepository, sellerRepository, userRepository);
    }

    private AdminService createService(String mainAdminEmail) {
        return new AdminService(orderRepository, productRepository, inventoryRepository, sellerRepository,
            userRepository, auditLogRepository, passwordEncoder, mainAdminEmail);
    }

    @Test
    void suspendingSellerDisablesAccountAndProducts() {
        User user = new User();
        user.setEmail("seller@example.com");
        SellerProfile seller = new SellerProfile();
        seller.setUser(user);
        Product product = new Product();
        product.setSeller(seller);
        product.setActive(true);
        when(sellerRepository.findById(7L)).thenReturn(Optional.of(seller));
        when(productRepository.findBySeller(seller)).thenReturn(List.of(product));

        AdminDtos.AdminSellerResponse response = createService()
            .updateSellerStatus(7L, SellerProfile.Status.SUSPENDED);

        assertEquals("SUSPENDED", response.status());
        assertFalse(user.isEnabled());
        assertFalse(product.isActive());
        verify(userRepository).save(user);
        verify(productRepository).saveAll(List.of(product));
    }

    @Test
    void cannotChangeOwnRoleOrStatus() {
        User actor = new User();
        actor.setId(1L);
        actor.setEmail("admin@example.com");
        actor.setRole(User.Role.ADMIN);
        when(userRepository.findByEmailIgnoreCase("admin@example.com")).thenReturn(Optional.of(actor));
        when(userRepository.findById(1L)).thenReturn(Optional.of(actor));

        ResponseStatusException roleException = assertThrows(
            ResponseStatusException.class,
            () -> createService("main@example.com").changeUserRole("admin@example.com", 1L, User.Role.CUSTOMER)
        );
        assertEquals(403, roleException.getStatusCode().value());

        ResponseStatusException statusException = assertThrows(
            ResponseStatusException.class,
            () -> createService("main@example.com").changeUserStatus("admin@example.com", 1L, false)
        );
        assertEquals(403, statusException.getStatusCode().value());
    }

    @Test
    void secondaryAdminCannotPromoteOrDisableAdmin() {
        User actor = new User();
        actor.setId(1L);
        actor.setEmail("secondary@example.com");
        actor.setRole(User.Role.ADMIN);
        User target = new User();
        target.setId(2L);
        target.setEmail("customer@example.com");
        target.setRole(User.Role.CUSTOMER);
        when(userRepository.findByEmailIgnoreCase("secondary@example.com")).thenReturn(Optional.of(actor));
        when(userRepository.findById(2L)).thenReturn(Optional.of(target));

        ResponseStatusException exception = assertThrows(
            ResponseStatusException.class,
            () -> createService("main@example.com").changeUserRole(
                "secondary@example.com", 2L, User.Role.ADMIN)
        );
        assertEquals(403, exception.getStatusCode().value());
    }

    @Test
    void changingSellerToCustomerSuspendsShopAndProducts() {
        User actor = new User();
        actor.setId(1L);
        actor.setEmail("main@example.com");
        actor.setRole(User.Role.ADMIN);
        User target = new User();
        target.setId(2L);
        target.setEmail("seller@example.com");
        target.setRole(User.Role.SELLER);
        SellerProfile seller = new SellerProfile();
        seller.setUser(target);
        Product product = new Product();
        product.setSeller(seller);
        product.setActive(true);

        when(userRepository.findByEmailIgnoreCase("main@example.com")).thenReturn(Optional.of(actor));
        when(userRepository.findById(2L)).thenReturn(Optional.of(target));
        when(sellerRepository.findByUser(target)).thenReturn(Optional.of(seller));
        when(productRepository.findBySeller(seller)).thenReturn(List.of(product));

        AdminDtos.UserResponse response = createService("main@example.com")
            .changeUserRole("main@example.com", 2L, User.Role.CUSTOMER);

        assertEquals("CUSTOMER", response.role());
        assertEquals(SellerProfile.Status.SUSPENDED, seller.getStatus());
        assertFalse(product.isActive());
    }

    @Test
    void listUsersReturnsAllAndAppliesSearchAndRoleFilters() {
        User customer = new User();
        customer.setEmail("alice@example.com");
        customer.setFirstName("Alice");
        customer.setLastName("Buyer");
        customer.setRole(User.Role.CUSTOMER);
        User seller = new User();
        seller.setEmail("bob@example.com");
        seller.setFirstName("Bob");
        seller.setLastName("Seller");
        seller.setRole(User.Role.SELLER);
        when(userRepository.findAll()).thenReturn(List.of(customer, seller));

        AdminService service = createService("admin@example.com");

        assertEquals(2, service.listUsers(null, null).size());
        assertEquals(1, service.listUsers("ALICE", "").size());
        assertEquals("alice@example.com", service.listUsers("alice", "").get(0).email());
        assertEquals("SELLER", service.listUsers(null, "seller").get(0).role());
    }

    @Test
    void cannotReactivateProductForSuspendedSeller() {
        SellerProfile seller = new SellerProfile();
        seller.setStatus(SellerProfile.Status.SUSPENDED);
        Product product = new Product();
        product.setSeller(seller);
        when(productRepository.findById(12L)).thenReturn(Optional.of(product));

        ResponseStatusException exception = assertThrows(
            ResponseStatusException.class,
            () -> createService().updateProductStatus(12L, true)
        );

        assertEquals(409, exception.getStatusCode().value());
        verifyNoInteractions(inventoryRepository);
    }
}
