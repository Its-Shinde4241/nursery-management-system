package com.app.nurseryServer.Repo;

import com.app.nurseryServer.model.Wishlist;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.EntityGraph;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface WishlistRepo extends JpaRepository<Wishlist, UUID> {
    Optional<Wishlist> findByWishlistId(String wishlistId);
    
    @EntityGraph(attributePaths = "products")
    @Query("SELECT w FROM Wishlist w WHERE w.user.userId = :userId")
    Optional<Wishlist> findByUserId(@Param("userId") String userId);
}
