package com.marketplace.controller;

import com.marketplace.dto.CatalogDtos;
import com.marketplace.entity.Category;
import com.marketplace.repository.CategoryRepository;
import com.marketplace.service.CatalogService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class CatalogController {
    private final CatalogService catalogService;
    private final CategoryRepository categoryRepository;

    public CatalogController(CatalogService catalogService, CategoryRepository categoryRepository) {
        this.catalogService = catalogService;
        this.categoryRepository = categoryRepository;
    }

    @GetMapping("/products")
    public List<CatalogDtos.ProductResponse> listProducts() {
        return catalogService.listProducts();
    }

    @GetMapping("/products/{id}")
    public CatalogDtos.ProductResponse getProduct(@PathVariable Long id) {
        return catalogService.getProduct(id);
    }

    @GetMapping("/categories")
    public List<Category> listCategories() {
        return categoryRepository.findAll();
    }

    @PostMapping("/categories")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    public Category createCategory(@Valid @RequestBody CatalogDtos.CategoryRequest request) {
        Category category = new Category();
        category.setName(request.name());
        category.setSlug(request.slug());
        if (request.parentId() != null) {
            category.setParent(categoryRepository.findById(request.parentId())
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(HttpStatus.BAD_REQUEST, "Parent category not found")));
        }
        return categoryRepository.save(category);
    }

    @PostMapping("/seller/products")
    @PreAuthorize("hasAnyRole('SELLER','ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    public CatalogDtos.ProductResponse createProduct(
        Authentication authentication,
        @Valid @RequestBody CatalogDtos.ProductRequest request
    ) {
        return catalogService.createProduct(authentication.getName(), request);
    }

    @DeleteMapping("/seller/products/{id}")
    @PreAuthorize("hasAnyRole('SELLER','ADMIN')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteProduct(Authentication authentication, @PathVariable Long id) {
        catalogService.deleteProduct(authentication.getName(), id);
    }
}
