package com.app.nurseryServer.Repo;

import com.app.nurseryServer.dto.ProductStatus;
import com.app.nurseryServer.model.Category;
import com.app.nurseryServer.model.Product;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface ProductRepo extends JpaRepository<Product, UUID> {
    Optional<Product> findByProductId(String productId);
    Page<Product> findProductsByCategory(Category category, Pageable pageable);
    Page<Product> findByStatus(ProductStatus status, Pageable pageable);
    boolean existsByName(String name);
}
