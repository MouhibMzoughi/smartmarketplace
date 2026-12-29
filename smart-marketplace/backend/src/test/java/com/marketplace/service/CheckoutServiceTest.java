package com.marketplace.service;

import com.marketplace.dto.OrderDtos;
import com.marketplace.repository.CartItemRepository;
import com.marketplace.repository.CartRepository;
import com.marketplace.repository.CommissionRepository;
import com.marketplace.repository.InventoryRepository;
import com.marketplace.repository.OrderRepository;
import com.marketplace.repository.PaymentRepository;
import com.marketplace.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@ExtendWith(MockitoExtension.class)
class CheckoutServiceTest {
    @Mock UserRepository userRepository;
    @Mock CartRepository cartRepository;
    @Mock CartItemRepository cartItemRepository;
    @Mock InventoryRepository inventoryRepository;
    @Mock OrderRepository orderRepository;
    @Mock PaymentRepository paymentRepository;
    @Mock CommissionRepository commissionRepository;

    private CheckoutService service;

    @BeforeEach
    void setUp() {
        service = new CheckoutService(
            userRepository,
            cartRepository,
            cartItemRepository,
            inventoryRepository,
            orderRepository,
            paymentRepository,
            commissionRepository,
            "test-webhook-secret",
            true
        );
    }

    @Test
    void webhookRejectsInvalidSecret() {
        ResponseStatusException exception = assertThrows(ResponseStatusException.class, () ->
            service.processWebhook(
                "wrong-secret",
                new OrderDtos.PaymentWebhookRequest("demo_test", "SUCCEEDED")
            )
        );

        assertEquals(401, exception.getStatusCode().value());
    }

    @Test
    void demoPaymentCanBeDisabled() {
        CheckoutService disabledService = new CheckoutService(
            userRepository,
            cartRepository,
            cartItemRepository,
            inventoryRepository,
            orderRepository,
            paymentRepository,
            commissionRepository,
            "test-webhook-secret",
            false
        );

        ResponseStatusException exception = assertThrows(ResponseStatusException.class, () ->
            disabledService.processDemoPayment("demo_test")
        );

        assertEquals(404, exception.getStatusCode().value());
    }
}
