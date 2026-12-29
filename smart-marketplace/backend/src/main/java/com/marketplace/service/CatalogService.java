package com.marketplace.service;

import com.marketplace.dto.CatalogDtos;
import com.marketplace.entity.Category;
import com.marketplace.entity.Inventory;
import com.marketplace.entity.Product;
import com.marketplace.entity.SellerProfile;
import com.marketplace.entity.User;
import com.marketplace.repository.CategoryRepository;
import com.marketplace.repository.InventoryRepository;
import com.marketplace.repository.ProductRepository;
import com.marketplace.repository.SellerProfileRepository;
import com.marketplace.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;

@Service
public class CatalogService {
    private final ProductRepository productRepository;
    private final InventoryRepository inventoryRepository;
    private final CategoryRepository categoryRepository;
    private final SellerProfileRepository sellerRepository;
    private final UserRepository userRepository;

    public CatalogService(
        ProductRepository productRepository,
        InventoryRepository inventoryRepository,
        CategoryRepository categoryRepository,
        SellerProfileRepository sellerRepository,
        UserRepository userRepository
    ) {
        this.productRepository = productRepository;
        this.inventoryRepository = inventoryRepository;
        this.categoryRepository = categoryRepository;
        this.sellerRepository = sellerRepository;
        this.userRepository = userRepository;
    }

    public List<CatalogDtos.ProductResponse> listProducts() {
        return productRepository.findByActiveTrue().stream().map(this::toResponse).toList();
    }

    public CatalogDtos.ProductResponse getProduct(Long id) {
        return toResponse(productRepository.findById(id)
            .filter(Product::isActive)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found")));
    }

    @Transactional
    public CatalogDtos.ProductResponse createProduct(String email, CatalogDtos.ProductRequest request) {
        User user = userRepository.findByEmailIgnoreCase(email)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        SellerProfile seller = sellerRepository.findByUser(user)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Seller profile required"));
        if (seller.getStatus() == SellerProfile.Status.SUSPENDED) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Votre compte vendeur est suspendu");
        }

        Category category = categoryRepository.findById(request.categoryId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Category not found"));

        Product product = new Product();
        product.setSeller(seller);
        product.setCategory(category);
        product.setName(request.name().trim());
        product.setDescription(request.description());
        product.setPrice(request.price());
        product.setCurrency(request.currency().trim().toUpperCase());
        product.setImageUrl(request.imageUrl());
        product = productRepository.save(product);

        Inventory inventory = new Inventory();
        inventory.setProduct(product);
        inventory.setQuantity(request.quantity() == null ? 0 : request.quantity());
        inventory.setUpdatedAt(Instant.now());
        inventoryRepository.save(inventory);
        return toResponse(product);
    }

    @Transactional
    public void deleteProduct(String email, Long id) {
        User user = userRepository.findByEmailIgnoreCase(email)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        SellerProfile seller = sellerRepository.findByUser(user)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
        Product product = productRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
        if (user.getRole() != User.Role.ADMIN && product.getSeller().getId().equals(seller.getId()) == false) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        product.setActive(false);
        productRepository.save(product);
    }

    private CatalogDtos.ProductResponse toResponse(Product product) {
        int quantity = inventoryRepository.findById(product.getId())
            .map(Inventory::getQuantity).orElse(0);
        return new CatalogDtos.ProductResponse(
            product.getId(),
            product.getName(),
            product.getDescription(),
            product.getPrice(),
            product.getCurrency(),
            product.getImageUrl(),
            product.isActive(),
            product.getCategory().getName(),
            product.getSeller().getShopName(),
            quantity
        );
    }
}
