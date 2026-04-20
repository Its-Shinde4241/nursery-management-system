package com.app.nurseryServer.Repo;

import com.app.nurseryServer.dto.ProductStatus;
import com.app.nurseryServer.model.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ProductRepo extends JpaRepository<Product, UUID> {
    Optional<Product> findByProductId(String productId);
    Optional<Product> findByName(String name);
    List<Product> findByCategoryId(UUID categoryId);
    List<Product> findByStatus(ProductStatus status);
    boolean existsByName(String name);
}
