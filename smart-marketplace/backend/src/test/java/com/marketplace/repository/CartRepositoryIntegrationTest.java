package com.marketplace.repository;

import com.marketplace.entity.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest(properties = {
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "spring.flyway.enabled=false"
})
@Import(ProductSalesAnalyticsRepository.class)
class CartRepositoryIntegrationTest {
    @Autowired UserRepository userRepository;
    @Autowired CartRepository cartRepository;
    @Autowired CartItemRepository cartItemRepository;
    @Autowired SellerProfileRepository sellerProfileRepository;
    @Autowired CategoryRepository categoryRepository;
    @Autowired ProductRepository productRepository;
    @Autowired UserAuditLogRepository userAuditLogRepository;
    @Autowired OrderRepository orderRepository;
    @Autowired OrderItemRepository orderItemRepository;
    @Autowired PaymentRepository paymentRepository;
    @Autowired ProductSalesAnalyticsRepository productSalesAnalyticsRepository;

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

    @Test
    void salesAggregatesUsePurchasePricesAndExcludeCancelledOrders() {
        User customer = new User();
        customer.setEmail("buyer@example.com");
        customer.setPasswordHash("hashed");
        customer.setFirstName("Buyer");
        customer.setLastName("Customer");
        customer = userRepository.saveAndFlush(customer);

        User sellerUser = new User();
        sellerUser.setEmail("sales-seller@example.com");
        sellerUser.setPasswordHash("hashed");
        sellerUser.setFirstName("Sales");
        sellerUser.setLastName("Seller");
        sellerUser.setRole(User.Role.SELLER);
        sellerUser = userRepository.saveAndFlush(sellerUser);

        SellerProfile seller = new SellerProfile();
        seller.setUser(sellerUser);
        seller.setShopName("Sales Shop");
        seller = sellerProfileRepository.saveAndFlush(seller);

        Category category = new Category();
        category.setName("Sales Category");
        category.setSlug("sales-category");
        category = categoryRepository.saveAndFlush(category);

        Product product = new Product();
        product.setSeller(seller);
        product.setCategory(category);
        product.setName("Historical-price product");
        product.setPrice(new BigDecimal("999.00"));
        product = productRepository.saveAndFlush(product);

        Order paidOrder = createOrder(customer, Order.Status.PAID, "2025-02-05T12:00:00Z");
        createOrderItem(paidOrder, product, seller, "12.50", 2);
        Payment payment = new Payment();
        payment.setOrder(paidOrder);
        payment.setProvider("test");
        payment.setProviderReference("sales-payment-1");
        payment.setAmount(new BigDecimal("25.00"));
        payment.setStatus(Payment.Status.SUCCEEDED);
        paymentRepository.saveAndFlush(payment);

        Order cancelledOrder = createOrder(customer, Order.Status.CANCELLED, "2025-02-05T13:00:00Z");
        createOrderItem(cancelledOrder, product, seller, "3.00", 4);

        Order refundedPaymentOrder = createOrder(customer, Order.Status.PAID, "2025-02-05T14:00:00Z");
        createOrderItem(refundedPaymentOrder, product, seller, "8.00", 5);
        Payment refundedPayment = new Payment();
        refundedPayment.setOrder(refundedPaymentOrder);
        refundedPayment.setProvider("test");
        refundedPayment.setProviderReference("sales-payment-refunded");
        refundedPayment.setAmount(new BigDecimal("40.00"));
        refundedPayment.setStatus(Payment.Status.REFUNDED);
        paymentRepository.saveAndFlush(refundedPayment);

        ProductSalesAnalyticsRepository.Criteria criteria = new ProductSalesAnalyticsRepository.Criteria(
            LocalDateTime.parse("2025-02-05T00:00:00"),
            LocalDateTime.parse("2025-02-06T00:00:00"),
            null,
            null,
            null,
            null,
            null
        );

        var summary = productSalesAnalyticsRepository.summary(criteria);
        assertEquals(2, summary.totalProductsSold());
        assertEquals(new BigDecimal("25.00"), summary.totalRevenue());
        assertEquals(1, summary.totalOrders());
        assertEquals(new BigDecimal("25.00"), summary.averageOrderValue());
        assertEquals(1, summary.purchasingCustomers());
        assertEquals(1, summary.distinctProducts());

        var productMetric = productSalesAnalyticsRepository.products(criteria, "revenue", 10, 0).get(0);
        assertEquals(new BigDecimal("25.00"), productMetric.revenue());
        assertEquals(2, productMetric.quantitySold());
        assertEquals(1, productSalesAnalyticsRepository.countProducts(criteria));
        assertEquals("2025-02-05", productSalesAnalyticsRepository.salesTrend(criteria, false).get(0).date());

        List<com.marketplace.dto.ProductSalesAnalyticsDtos.PurchaseRow> history =
            productSalesAnalyticsRepository.purchaseHistory(criteria, 0, 10).items();
        assertEquals(3, history.size());
        var cancelledRow = history.stream().filter(row -> row.orderId() == cancelledOrder.getId()).findFirst().orElseThrow();
        assertEquals(new BigDecimal("3.00"), cancelledRow.unitPrice());
        assertEquals(new BigDecimal("12.00"), cancelledRow.totalAmount());
    }

    private Order createOrder(User customer, Order.Status status, String createdAt) {
        Order order = new Order();
        order.setCustomer(customer);
        order.setStatus(status);
        order.setTotalAmount(new BigDecimal("25.00"));
        order.setCreatedAt(Instant.parse(createdAt));
        return orderRepository.saveAndFlush(order);
    }

    private void createOrderItem(Order order, Product product, SellerProfile seller, String unitPrice, int quantity) {
        OrderItem item = new OrderItem();
        item.setOrder(order);
        item.setProduct(product);
        item.setSeller(seller);
        item.setUnitPrice(new BigDecimal(unitPrice));
        item.setQuantity(quantity);
        orderItemRepository.saveAndFlush(item);
    }
}
