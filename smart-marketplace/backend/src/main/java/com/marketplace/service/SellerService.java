package com.marketplace.service;

import com.marketplace.dto.SellerDtos;
import com.marketplace.entity.Inventory;
import com.marketplace.entity.Order;
import com.marketplace.entity.OrderItem;
import com.marketplace.entity.Commission;
import com.marketplace.entity.Product;
import com.marketplace.entity.SellerProfile;
import com.marketplace.entity.User;
import com.marketplace.repository.CommissionRepository;
import com.marketplace.repository.InventoryRepository;
import com.marketplace.repository.OrderItemRepository;
import com.marketplace.repository.ProductRepository;
import com.marketplace.repository.SellerProfileRepository;
import com.marketplace.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class SellerService {
    private final UserRepository userRepository;
    private final SellerProfileRepository sellerRepository;
    private final ProductRepository productRepository;
    private final InventoryRepository inventoryRepository;
    private final OrderItemRepository orderItemRepository;
    private final CommissionRepository commissionRepository;

    public SellerService(
        UserRepository userRepository,
        SellerProfileRepository sellerRepository,
        ProductRepository productRepository,
        InventoryRepository inventoryRepository,
        OrderItemRepository orderItemRepository,
        CommissionRepository commissionRepository
    ) {
        this.userRepository = userRepository;
        this.sellerRepository = sellerRepository;
        this.productRepository = productRepository;
        this.inventoryRepository = inventoryRepository;
        this.orderItemRepository = orderItemRepository;
        this.commissionRepository = commissionRepository;
    }

    @Transactional(readOnly = true)
    public SellerDtos.DashboardResponse getDashboard(String email) {
        SellerProfile seller = getSeller(email);
        List<Product> products = productRepository.findBySellerOrderByCreatedAtDesc(seller);
        List<OrderItem> allSales = orderItemRepository.findBySellerOrderByOrderCreatedAtDesc(seller);
        List<OrderItem> paidSales = allSales.stream().filter(this::isPaid).toList();

        BigDecimal grossSales = paidSales.stream()
            .map(this::getSubtotal)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal commissions = commissionRepository.findBySeller(seller).stream()
            .filter(commission -> isPaid(commission.getOrderItem()))
            .map(Commission::getAmount)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal netSales = grossSales.subtract(commissions);

        long unitsSold = paidSales.stream().mapToLong(OrderItem::getQuantity).sum();
        long activeProducts = products.stream().filter(Product::isActive).count();
        long inactiveProducts = products.stream().filter(product -> !product.isActive()).count();

        List<SellerDtos.SaleResponse> recentSales = allSales.stream()
            .limit(10)
            .map(this::toSaleResponse)
            .toList();

        return new SellerDtos.DashboardResponse(
            seller.getShopName(),
            seller.getStatus().name(),
            seller.getCommissionRate(),
            activeProducts,
            inactiveProducts,
            unitsSold,
            grossSales,
            commissions,
            netSales,
            getSalesByDay(paidSales),
            recentSales,
            products.stream().map(this::toProductResponse).toList()
        );
    }

    @Transactional(readOnly = true)
    public List<SellerDtos.ProductResponse> getProducts(String email) {
        return productRepository.findBySellerOrderByCreatedAtDesc(getSeller(email)).stream()
            .map(this::toProductResponse)
            .toList();
    }

    private SellerProfile getSeller(String email) {
        User user = userRepository.findByEmailIgnoreCase(email)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        if (user.getRole() != User.Role.SELLER) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Accès réservé aux vendeurs");
        }
        SellerProfile seller = sellerRepository.findByUser(user)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Profil vendeur introuvable"));
        if (seller.getStatus() == SellerProfile.Status.SUSPENDED) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Votre compte vendeur est suspendu");
        }
        return seller;
    }

    private boolean isPaid(OrderItem item) {
        Order.Status status = item.getOrder().getStatus();
        return status == Order.Status.PAID || status == Order.Status.SHIPPED || status == Order.Status.DELIVERED;
    }

    private BigDecimal getSubtotal(OrderItem item) {
        return item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity()));
    }

    private int getQuantity(Product product) {
        return inventoryRepository.findById(product.getId())
            .map(Inventory::getQuantity)
            .orElse(0);
    }

    private SellerDtos.ProductResponse toProductResponse(Product product) {
        return new SellerDtos.ProductResponse(
            product.getId(),
            product.getName(),
            product.getCategory().getName(),
            product.getPrice(),
            product.getCurrency(),
            getQuantity(product),
            product.isActive(),
            product.getCreatedAt()
        );
    }

    private SellerDtos.SaleResponse toSaleResponse(OrderItem item) {
        return new SellerDtos.SaleResponse(
            item.getOrder().getId(),
            item.getProduct().getName(),
            item.getQuantity(),
            item.getUnitPrice(),
            getSubtotal(item),
            item.getProduct().getCurrency(),
            item.getOrder().getStatus().name(),
            item.getOrder().getCreatedAt()
        );
    }

    private List<SellerDtos.SalesPoint> getSalesByDay(List<OrderItem> paidSales) {
        Map<LocalDate, BigDecimal> totals = new LinkedHashMap<>();
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        for (int offset = 6; offset >= 0; offset--) {
            totals.put(today.minusDays(offset), BigDecimal.ZERO);
        }
        for (OrderItem item : paidSales) {
            LocalDate date = item.getOrder().getCreatedAt().atZone(ZoneOffset.UTC).toLocalDate();
            if (totals.containsKey(date)) {
                totals.put(date, totals.get(date).add(getSubtotal(item)));
            }
        }
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd MMM");
        List<SellerDtos.SalesPoint> points = new ArrayList<>();
        totals.forEach((date, total) -> points.add(new SellerDtos.SalesPoint(date.format(formatter), total)));
        return points;
    }
}
