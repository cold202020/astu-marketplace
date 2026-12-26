package com.marketplace.astu_marketplace.repository;

import com.marketplace.astu_marketplace.model.Product;
import com.marketplace.astu_marketplace.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {
    List<Product> findBySellerOrderByCreatedAtDesc(User seller);
    Optional<Product> findByIdAndSeller(Long id, User seller);
}
