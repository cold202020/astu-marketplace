package com.marketplace.astu_marketplace.repository;

import com.marketplace.astu_marketplace.model.Product;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductRepository extends JpaRepository<Product, Long> {
}
