package com.marketplace.repository;

import com.marketplace.entity.Product;
import com.marketplace.entity.SellerProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ProductRepository extends JpaRepository<Product, Long> {
    List<Product> findByActiveTrue();
    List<Product> findBySeller(SellerProfile seller);
    List<Product> findBySellerOrderByCreatedAtDesc(SellerProfile seller);
}
