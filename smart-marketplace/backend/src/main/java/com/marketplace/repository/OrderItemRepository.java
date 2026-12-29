package com.marketplace.repository;

import com.marketplace.entity.OrderItem;
import com.marketplace.entity.SellerProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {
    @Query("select item from OrderItem item where item.seller = :seller order by item.order.createdAt desc")
    List<OrderItem> findBySellerOrderByOrderCreatedAtDesc(@Param("seller") SellerProfile seller);
}
