package com.app.nurseryServer.Repo;

import com.app.nurseryServer.model.Review;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ReviewRepo extends JpaRepository<Review, UUID> {
    Optional<Review> findByReviewId(String reviewId);
    @Query("SELECT r FROM Review r WHERE r.product.productId = :productId")
    List<Review> findByProductProductId(@Param("productId") String productId);
    
    @Query("SELECT r FROM Review r WHERE r.user.userId = :userId")
    List<Review> findByUserId(@Param("userId") String userId);
    
    @Query("SELECT CASE WHEN COUNT(r) > 0 THEN true ELSE false END FROM Review r WHERE r.product.id = :productId AND r.user.userId = :userId")
    boolean existsByProductIdAndUserId(@Param("productId") UUID productId, @Param("userId") String userId);
}
