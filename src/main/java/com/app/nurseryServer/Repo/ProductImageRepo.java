package com.app.nurseryServer.Repo;

import com.app.nurseryServer.model.ProductImage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ProductImageRepo extends JpaRepository<ProductImage, UUID> {
    Optional<ProductImage> findByImageId(String imageId);
    List<ProductImage> findByProductId(UUID productId);
    void deleteByProductId(UUID productId);

    void deleteByImageUrlIn(List<String> imageUrls);
}
