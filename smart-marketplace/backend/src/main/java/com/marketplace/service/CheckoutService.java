package com.marketplace.service;

import com.marketplace.dto.OrderDtos;
import com.marketplace.entity.Cart;
import com.marketplace.entity.CartItem;
import com.marketplace.entity.Commission;
import com.marketplace.entity.Inventory;
import com.marketplace.entity.Order;
import com.marketplace.entity.OrderItem;
import com.marketplace.entity.Payment;
import com.marketplace.entity.Product;
import com.marketplace.entity.User;
import com.marketplace.repository.CartItemRepository;
import com.marketplace.repository.CartRepository;
import com.marketplace.repository.CommissionRepository;
import com.marketplace.repository.InventoryRepository;
import com.marketplace.repository.OrderRepository;
import com.marketplace.repository.PaymentRepository;
import com.marketplace.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.UUID;

@Service
public class CheckoutService {
    private final UserRepository userRepository;
    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final InventoryRepository inventoryRepository;
    private final OrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final CommissionRepository commissionRepository;
    private final String webhookSecret;
    private final boolean demoEnabled;

    public CheckoutService(
        UserRepository userRepository,
        CartRepository cartRepository,
        CartItemRepository cartItemRepository,
        InventoryRepository inventoryRepository,
        OrderRepository orderRepository,
        PaymentRepository paymentRepository,
        CommissionRepository commissionRepository,
        @Value("${app.payment.webhook-secret}") String webhookSecret,
        @Value("${app.payment.demo-enabled:true}") boolean demoEnabled
    ) {
        this.userRepository = userRepository;
        this.cartRepository = cartRepository;
        this.cartItemRepository = cartItemRepository;
        this.inventoryRepository = inventoryRepository;
        this.orderRepository = orderRepository;
        this.paymentRepository = paymentRepository;
        this.commissionRepository = commissionRepository;
        this.webhookSecret = webhookSecret;
        this.demoEnabled = demoEnabled;
    }

    @Transactional
    public OrderDtos.CheckoutResponse checkout(String email, OrderDtos.CheckoutRequest request) {
        User customer = getCustomer(email);
        Cart cart = cartRepository.findByUser(customer)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "Le panier est vide"));
        if (cart.getItems().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Le panier est vide");
        }

        BigDecimal total = BigDecimal.ZERO;
        String currency = cart.getItems().get(0).getProduct().getCurrency();

        for (CartItem cartItem : cart.getItems()) {
            Product product = cartItem.getProduct();
            if (!product.isActive()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Le produit " + product.getName() + " n'est plus disponible");
            }
            if (!currency.equals(product.getCurrency())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Tous les produits doivent utiliser la même devise");
            }
            Inventory inventory = inventoryRepository.findByProductIdForUpdate(product.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "Stock indisponible pour " + product.getName()));
            if (cartItem.getQuantity() > inventory.getQuantity()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Stock insuffisant pour " + product.getName());
            }
            total = total.add(product.getPrice().multiply(BigDecimal.valueOf(cartItem.getQuantity())));
        }

        Order order = new Order();
        order.setCustomer(customer);
        order.setStatus(Order.Status.PENDING);
        order.setTotalAmount(total.setScale(2, RoundingMode.HALF_UP));
        order.setCurrency(currency);
        order.setCampaignSource(request.campaignSource());
        order.setCampaignMedium(request.campaignMedium());
        order.setCampaignName(request.campaignName());
        order = orderRepository.save(order);

        for (CartItem cartItem : cart.getItems()) {
            Product product = cartItem.getProduct();
            OrderItem orderItem = new OrderItem();
            orderItem.setOrder(order);
            orderItem.setProduct(product);
            orderItem.setSeller(product.getSeller());
            orderItem.setUnitPrice(product.getPrice());
            orderItem.setQuantity(cartItem.getQuantity());
            order.getItems().add(orderItem);
            orderRepository.flush();
        }
        for (OrderItem item : order.getItems()) {
            if (item.getId() == null) {
                item.setOrder(order);
            }
        }
        orderRepository.save(order);

        String providerReference = "demo_" + UUID.randomUUID();
        Payment payment = new Payment();
        payment.setOrder(order);
        payment.setProvider("DEMO");
        payment.setProviderReference(providerReference);
        payment.setAmount(order.getTotalAmount());
        payment.setStatus(Payment.Status.PENDING);
        paymentRepository.save(payment);

        return new OrderDtos.CheckoutResponse(
            order.getId(),
            order.getStatus().name(),
            order.getTotalAmount(),
            order.getCurrency(),
            providerReference,
            payment.getStatus().name()
        );
    }

    @Transactional(readOnly = true)
    public List<OrderDtos.OrderResponse> listOrders(String email) {
        User customer = getCustomer(email);
        return orderRepository.findByCustomerOrderByCreatedAtDesc(customer).stream()
            .map(this::toOrderResponse)
            .toList();
    }

    @Transactional(readOnly = true)
    public OrderDtos.OrderResponse getOrder(String email, Long orderId) {
        User customer = getCustomer(email);
        Order order = orderRepository.findByIdAndCustomer(orderId, customer)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Commande introuvable"));
        return toOrderResponse(order);
    }

    @Transactional
    public OrderDtos.PaymentWebhookResponse processWebhook(
        String suppliedSecret,
        OrderDtos.PaymentWebhookRequest request
    ) {
        if (!MessageDigest.isEqual(
            webhookSecret.getBytes(StandardCharsets.UTF_8),
            suppliedSecret == null ? new byte[0] : suppliedSecret.getBytes(StandardCharsets.UTF_8)
        )) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Secret webhook invalide");
        }
        return processPayment(request.providerReference(), request.status());
    }

    @Transactional
    public OrderDtos.PaymentWebhookResponse processDemoPayment(String providerReference) {
        if (!demoEnabled) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Paiement de demonstration désactivé");
        }
        return processPayment(providerReference, "SUCCEEDED");
    }

    private OrderDtos.PaymentWebhookResponse processPayment(String providerReference, String status) {
        Payment payment = paymentRepository.findByProviderReference(providerReference)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Paiement introuvable"));

        if (payment.getStatus() == Payment.Status.SUCCEEDED && "SUCCEEDED".equalsIgnoreCase(status)) {
            return new OrderDtos.PaymentWebhookResponse(
                payment.getOrder().getId(),
                payment.getOrder().getStatus().name(),
                payment.getStatus().name()
            );
        }

        if ("SUCCEEDED".equalsIgnoreCase(status)) {
            Order order = payment.getOrder();
            for (OrderItem item : order.getItems()) {
                Inventory inventory = inventoryRepository.findByProductIdForUpdate(item.getProduct().getId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "Stock introuvable"));
                if (item.getQuantity() > inventory.getQuantity()) {
                    payment.setStatus(Payment.Status.FAILED);
                    order.setStatus(Order.Status.CANCELLED);
                    paymentRepository.save(payment);
                    orderRepository.save(order);
                    return new OrderDtos.PaymentWebhookResponse(order.getId(), order.getStatus().name(), payment.getStatus().name());
                }
            }
            for (OrderItem item : order.getItems()) {
                Inventory inventory = inventoryRepository.findByProductIdForUpdate(item.getProduct().getId()).orElseThrow();
                inventory.setQuantity(inventory.getQuantity() - item.getQuantity());
                inventoryRepository.save(inventory);

                BigDecimal subtotal = item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity()));
                BigDecimal rate = item.getSeller().getCommissionRate();
                BigDecimal commissionAmount = subtotal.multiply(rate).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
                Commission commission = new Commission();
                commission.setOrderItem(item);
                commission.setSeller(item.getSeller());
                commission.setRate(rate);
                commission.setAmount(commissionAmount);
                commissionRepository.save(commission);
            }
            payment.setStatus(Payment.Status.SUCCEEDED);
            order.setStatus(Order.Status.PAID);
            paymentRepository.save(payment);
            orderRepository.save(order);
            cartRepository.findByUser(order.getCustomer()).ifPresent(cart -> {
                cartItemRepository.deleteAll(cart.getItems());
                cart.getItems().clear();
                cartRepository.save(cart);
            });
        } else if ("FAILED".equalsIgnoreCase(status)) {
            payment.setStatus(Payment.Status.FAILED);
            payment.getOrder().setStatus(Order.Status.CANCELLED);
            paymentRepository.save(payment);
            orderRepository.save(payment.getOrder());
        } else if ("REFUNDED".equalsIgnoreCase(status)) {
            if (payment.getStatus() != Payment.Status.REFUNDED) {
                for (OrderItem item : payment.getOrder().getItems()) {
                    Inventory inventory = inventoryRepository.findByProductIdForUpdate(item.getProduct().getId()).orElseThrow();
                    inventory.setQuantity(inventory.getQuantity() + item.getQuantity());
                    inventoryRepository.save(inventory);
                }
                payment.setStatus(Payment.Status.REFUNDED);
                payment.getOrder().setStatus(Order.Status.REFUNDED);
                paymentRepository.save(payment);
                orderRepository.save(payment.getOrder());
            }
        } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Statut de paiement inconnu");
        }

        return new OrderDtos.PaymentWebhookResponse(
            payment.getOrder().getId(),
            payment.getOrder().getStatus().name(),
            payment.getStatus().name()
        );
    }

    private User getCustomer(String email) {
        User user = userRepository.findByEmailIgnoreCase(email)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        if (user.getRole() != User.Role.CUSTOMER) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Seuls les clients peuvent passer commande");
        }
        return user;
    }

    private OrderDtos.OrderResponse toOrderResponse(Order order) {
        List<OrderDtos.OrderItemResponse> items = order.getItems().stream()
            .map(item -> new OrderDtos.OrderItemResponse(
                item.getProduct().getId(),
                item.getProduct().getName(),
                item.getUnitPrice(),
                item.getQuantity(),
                item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity()))
            ))
            .toList();
        return new OrderDtos.OrderResponse(
            order.getId(),
            order.getStatus().name(),
            order.getTotalAmount(),
            order.getCurrency(),
            order.getCreatedAt(),
            items
        );
    }
}
