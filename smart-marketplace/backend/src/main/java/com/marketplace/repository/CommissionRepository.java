package com.marketplace.repository;

import com.marketplace.entity.Commission;
import com.marketplace.entity.SellerProfile;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CommissionRepository extends JpaRepository<Commission, Long> {
    java.util.List<Commission> findBySeller(SellerProfile seller);
}
