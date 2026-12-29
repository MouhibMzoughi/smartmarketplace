package com.marketplace.service;

import com.marketplace.dto.AdminDtos;
import com.marketplace.entity.Inventory;
import com.marketplace.entity.Order;
import com.marketplace.entity.OrderItem;
import com.marketplace.entity.Product;
import com.marketplace.entity.SellerProfile;
import com.marketplace.entity.User;
import com.marketplace.entity.UserAuditLog;
import com.marketplace.repository.InventoryRepository;
import com.marketplace.repository.OrderRepository;
import com.marketplace.repository.ProductRepository;
import com.marketplace.repository.SellerProfileRepository;
import com.marketplace.repository.UserAuditLogRepository;
import com.marketplace.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class AdminService {
    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final InventoryRepository inventoryRepository;
    private final SellerProfileRepository sellerRepository;
    private final UserRepository userRepository;
    private final UserAuditLogRepository auditLogRepository;
    private final PasswordEncoder passwordEncoder;
    private final String mainAdminEmail;

    @Autowired
    public AdminService(
        OrderRepository orderRepository,
        ProductRepository productRepository,
        InventoryRepository inventoryRepository,
        SellerProfileRepository sellerRepository,
        UserRepository userRepository,
        UserAuditLogRepository auditLogRepository,
        PasswordEncoder passwordEncoder,
        @Value("${app.main-admin-email:}") String mainAdminEmail
    ) {
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
        this.inventoryRepository = inventoryRepository;
        this.sellerRepository = sellerRepository;
        this.userRepository = userRepository;
        this.auditLogRepository = auditLogRepository;
        this.passwordEncoder = passwordEncoder;
        this.mainAdminEmail = mainAdminEmail;
    }

    public AdminService(
        OrderRepository orderRepository,
        ProductRepository productRepository,
        InventoryRepository inventoryRepository,
        SellerProfileRepository sellerRepository,
        UserRepository userRepository
    ) {
        this(orderRepository, productRepository, inventoryRepository, sellerRepository, userRepository,
            null, null, "");
    }

    @Transactional(readOnly = true)
    public AdminDtos.DashboardResponse getDashboard() {
        List<Order> orders = orderRepository.findAllByOrderByCreatedAtDesc();
        List<Product> products = productRepository.findAll();

        long paidOrders = orders.stream().filter(order -> order.getStatus() == Order.Status.PAID).count();
        long pendingOrders = orders.stream().filter(order -> order.getStatus() == Order.Status.PENDING).count();
        long activeProducts = products.stream().filter(Product::isActive).count();
        long activeSellers = sellerRepository.findAll().stream()
            .filter(seller -> seller.getStatus() == SellerProfile.Status.APPROVED)
            .count();

        BigDecimal revenue = orders.stream()
            .filter(order -> order.getStatus() == Order.Status.PAID)
            .map(Order::getTotalAmount)
            .reduce(BigDecimal.ZERO, BigDecimal::add);

        List<AdminDtos.SalesPoint> sales = getSalesByDay(orders);

        List<AdminDtos.RecentOrder> recentOrders = orders.stream()
            .limit(8)
            .map(order -> new AdminDtos.RecentOrder(
                order.getId(),
                order.getCustomer().getEmail(),
                order.getStatus().name(),
                order.getTotalAmount(),
                order.getCurrency(),
                order.getCreatedAt(),
                order.getItems().stream().mapToInt(OrderItem::getQuantity).sum()
            ))
            .toList();

        List<AdminDtos.RecentProduct> recentProducts = products.stream()
            .sorted(Comparator.comparing(Product::getCreatedAt).reversed())
            .limit(8)
            .map(product -> new AdminDtos.RecentProduct(
                product.getId(),
                product.getName(),
                product.getCategory().getName(),
                product.getSeller().getShopName(),
                product.getPrice(),
                product.getCurrency(),
                getQuantity(product),
                product.isActive(),
                product.getCreatedAt()
            ))
            .toList();

        return new AdminDtos.DashboardResponse(
            paidOrders,
            pendingOrders,
            activeProducts,
            activeSellers,
            revenue,
            sales,
            recentOrders,
            recentProducts
        );
    }

    @Transactional(readOnly = true)
    public List<AdminDtos.AdminProductResponse> listProducts() {
        return productRepository.findAll().stream()
            .sorted(Comparator.comparing(Product::getCreatedAt).reversed())
            .map(product -> new AdminDtos.AdminProductResponse(
                product.getId(),
                product.getSeller().getId(),
                product.getName(),
                product.getCategory().getName(),
                product.getSeller().getShopName(),
                product.getSeller().getStatus().name(),
                product.getPrice(),
                product.getCurrency(),
                getQuantity(product),
                product.isActive(),
                product.getCreatedAt()
            ))
            .toList();
    }

    @Transactional(readOnly = true)
    public List<AdminDtos.AdminSellerResponse> listSellers() {
        return sellerRepository.findAll().stream()
            .sorted(Comparator.comparing((SellerProfile seller) -> seller.getUser().getCreatedAt()).reversed())
            .map(this::toSellerResponse)
            .toList();
    }

    @Transactional(readOnly = true)
    public List<AdminDtos.UserResponse> listUsers(String search, String role) {
        String query = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);
        User.Role roleFilter = null;
        if (role != null && !role.isBlank()) {
            try {
                roleFilter = User.Role.valueOf(role.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ex) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Rôle utilisateur invalide");
            }
        }
        User.Role finalRoleFilter = roleFilter;

        return userRepository.findAll().stream()
            .filter(user -> finalRoleFilter == null || user.getRole() == finalRoleFilter)
            .filter(user -> query.isEmpty()
                || user.getEmail().toLowerCase(Locale.ROOT).contains(query)
                || user.getFirstName().toLowerCase(Locale.ROOT).contains(query)
                || user.getLastName().toLowerCase(Locale.ROOT).contains(query))
            .sorted(Comparator.comparing(User::getCreatedAt).reversed())
            .map(this::toUserResponse)
            .toList();
    }

    @Transactional
    public AdminDtos.UserResponse createUser(String actorEmail, AdminDtos.CreateUserRequest request) {
        User actor = getUser(actorEmail);
        if (request.role() == User.Role.ADMIN && !isMainAdmin(actor)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Seul l'administrateur principal peut créer un administrateur");
        }
        if (userRepository.existsByEmailIgnoreCase(request.email())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already registered");
        }
        if (request.role() == User.Role.SELLER
            && (request.shopName() == null || request.shopName().isBlank())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "shopName is required for sellers");
        }
        if (passwordEncoder == null) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Password encoder unavailable");
        }

        User user = new User();
        user.setEmail(request.email().trim().toLowerCase(Locale.ROOT));
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setFirstName(request.firstName().trim());
        user.setLastName(request.lastName().trim());
        user.setRole(request.role());
        user.setEnabled(true);
        user = userRepository.save(user);

        if (request.role() == User.Role.SELLER) {
            SellerProfile seller = new SellerProfile();
            seller.setUser(user);
            seller.setShopName(request.shopName().trim());
            seller.setStatus(SellerProfile.Status.PENDING);
            sellerRepository.save(seller);
        }

        recordAudit(actorEmail, user, "CREATE_USER", null, user.getRole().name(),
            "enabled=true");
        return toUserResponse(user);
    }

    @Transactional
    public AdminDtos.UserResponse changeUserRole(String actorEmail, Long userId, User.Role newRole) {
        User actor = getUser(actorEmail);
        User target = userRepository.findById(userId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Utilisateur introuvable"));
        if (actor.getId().equals(target.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Vous ne pouvez pas modifier votre propre rôle");
        }
        if (isMainAdmin(target)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Le compte administrateur principal ne peut pas être modifié");
        }

        if (newRole == User.Role.ADMIN || target.getRole() == User.Role.ADMIN) {
            if (!isMainAdmin(actor)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Seul l'administrateur principal peut promouvoir ou rétrograder un administrateur");
            }
        }

        User.Role oldRole = target.getRole();
        if (oldRole == newRole) {
            return toUserResponse(target);
        }

        target.setRole(newRole);
        User savedTarget = userRepository.save(target);
        if (savedTarget != null) {
            target = savedTarget;
        }
        updateSellerForRoleChange(target, oldRole, newRole);
        recordAudit(actorEmail, target, "CHANGE_ROLE", oldRole.name(), newRole.name(), null);
        return toUserResponse(target);
    }

    @Transactional
    public AdminDtos.UserResponse changeUserStatus(String actorEmail, Long userId, boolean enabled) {
        User actor = getUser(actorEmail);
        User target = userRepository.findById(userId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Utilisateur introuvable"));
        if (actor.getId().equals(target.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Vous ne pouvez pas modifier votre propre statut");
        }
        if (isMainAdmin(target)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Le compte administrateur principal ne peut pas être modifié");
        }
        if (target.getRole() == User.Role.ADMIN && !isMainAdmin(actor)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                "Seul l'administrateur principal peut activer ou désactiver un administrateur");
        }

        boolean oldEnabled = target.isEnabled();
        if (oldEnabled == enabled) {
            return toUserResponse(target);
        }
        target.setEnabled(enabled);
        User savedTarget = userRepository.save(target);
        if (savedTarget != null) {
            target = savedTarget;
        }

        if (!enabled) {
            suspendSeller(target);
        }
        recordAudit(actorEmail, target, "CHANGE_STATUS",
            String.valueOf(oldEnabled), String.valueOf(enabled), null);
        return toUserResponse(target);
    }

    @Transactional
    public AdminDtos.AdminSellerResponse updateSellerStatus(Long sellerId, SellerProfile.Status status) {
        return updateSellerStatus("SYSTEM", sellerId, status);
    }

    @Transactional
    public AdminDtos.AdminSellerResponse updateSellerStatus(
        String actorEmail,
        Long sellerId,
        SellerProfile.Status status
    ) {
        SellerProfile seller = sellerRepository.findById(sellerId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Vendeur introuvable"));
        if (status == SellerProfile.Status.PENDING) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le statut doit être APPROVED ou SUSPENDED");
        }
        seller.setStatus(status);
        seller.getUser().setEnabled(status != SellerProfile.Status.SUSPENDED);
        userRepository.save(seller.getUser());
        sellerRepository.save(seller);

        if (status == SellerProfile.Status.SUSPENDED) {
            suspendProducts(seller);
        }
        recordAudit(actorEmail, seller.getUser(), "SELLER_STATUS_CHANGE",
            null, status.name(), "sellerProfileId=" + seller.getId());

        return toSellerResponse(seller);
    }

    @Transactional
    public AdminDtos.AdminProductResponse updateProductStatus(Long productId, boolean active) {
        Product product = productRepository.findById(productId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Produit introuvable"));
        if (active && product.getSeller().getStatus() == SellerProfile.Status.SUSPENDED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Un vendeur suspendu ne peut pas publier de produits");
        }
        product.setActive(active);
        return toAdminProductResponse(productRepository.save(product));
    }

    private User getUser(String email) {
        return userRepository.findByEmailIgnoreCase(email)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Administrateur introuvable"));
    }

    private boolean isMainAdmin(User user) {
        return mainAdminEmail != null
            && !mainAdminEmail.isBlank()
            && user.getEmail().equalsIgnoreCase(mainAdminEmail.trim());
    }

    private void updateSellerForRoleChange(User user, User.Role oldRole, User.Role newRole) {
        if (newRole == User.Role.SELLER) {
            SellerProfile seller = sellerRepository.findByUser(user).orElseGet(() -> {
                SellerProfile created = new SellerProfile();
                created.setUser(user);
                created.setShopName(user.getFirstName() + " " + user.getLastName());
                return created;
            });
            seller.setStatus(SellerProfile.Status.PENDING);
            sellerRepository.save(seller);
        } else if (oldRole == User.Role.SELLER) {
            suspendSeller(user);
        }
    }

    private void suspendSeller(User user) {
        sellerRepository.findByUser(user).ifPresent(seller -> {
            seller.setStatus(SellerProfile.Status.SUSPENDED);
            sellerRepository.save(seller);
            suspendProducts(seller);
        });
    }

    private void suspendProducts(SellerProfile seller) {
        List<Product> products = productRepository.findBySeller(seller);
        if (products.isEmpty()) {
            return;
        }
        products.forEach(product -> product.setActive(false));
        productRepository.saveAll(products);
    }

    private void recordAudit(String actorEmail, User target, String action,
                             String oldValue, String newValue, String details) {
        if (auditLogRepository == null) {
            return;
        }
        UserAuditLog log = new UserAuditLog();
        log.setActorEmail(actorEmail);
        log.setTargetUser(target);
        log.setAction(action);
        log.setOldValue(oldValue);
        log.setNewValue(newValue);
        log.setDetails(details);
        auditLogRepository.save(log);
    }

    private AdminDtos.UserResponse toUserResponse(User user) {
        String sellerStatus = sellerRepository.findByUser(user)
            .map(seller -> seller.getStatus().name())
            .orElse(null);
        return new AdminDtos.UserResponse(
            user.getId(),
            user.getEmail(),
            user.getFirstName(),
            user.getLastName(),
            user.getRole().name(),
            user.isEnabled(),
            isMainAdmin(user),
            sellerStatus,
            user.getCreatedAt()
        );
    }

    private AdminDtos.AdminSellerResponse toSellerResponse(SellerProfile seller) {
        User user = seller.getUser();
        return new AdminDtos.AdminSellerResponse(
            seller.getId(),
            user.getEmail(),
            user.getFirstName(),
            user.getLastName(),
            seller.getShopName(),
            seller.getStatus().name(),
            user.getCreatedAt()
        );
    }

    private AdminDtos.AdminProductResponse toAdminProductResponse(Product product) {
        return new AdminDtos.AdminProductResponse(
            product.getId(),
            product.getSeller().getId(),
            product.getName(),
            product.getCategory().getName(),
            product.getSeller().getShopName(),
            product.getSeller().getStatus().name(),
            product.getPrice(),
            product.getCurrency(),
            getQuantity(product),
            product.isActive(),
            product.getCreatedAt()
        );
    }

    private int getQuantity(Product product) {
        return inventoryRepository.findById(product.getId())
            .map(Inventory::getQuantity)
            .orElse(0);
    }

    private List<AdminDtos.SalesPoint> getSalesByDay(List<Order> orders) {
        Map<LocalDate, BigDecimal> revenueByDay = new LinkedHashMap<>();
        Map<LocalDate, Long> ordersByDay = new LinkedHashMap<>();
        LocalDate today = LocalDate.now(ZoneOffset.UTC);

        for (int offset = 6; offset >= 0; offset--) {
            LocalDate date = today.minusDays(offset);
            revenueByDay.put(date, BigDecimal.ZERO);
            ordersByDay.put(date, 0L);
        }

        for (Order order : orders) {
            if (order.getStatus() != Order.Status.PAID) continue;
            LocalDate date = order.getCreatedAt().atZone(ZoneOffset.UTC).toLocalDate();
            if (!revenueByDay.containsKey(date)) continue;
            revenueByDay.put(date, revenueByDay.get(date).add(order.getTotalAmount()));
            ordersByDay.put(date, ordersByDay.get(date) + 1);
        }

        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd MMM");
        List<AdminDtos.SalesPoint> points = new ArrayList<>();
        revenueByDay.forEach((date, revenue) ->
            points.add(new AdminDtos.SalesPoint(date.format(formatter), revenue, ordersByDay.get(date)))
        );
        return points;
    }
}
