package com.marketplace.astu_marketplace.repository;

import com.marketplace.astu_marketplace.model.Category;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoryRepository extends JpaRepository<Category, Long> {
}
