package com.app.nurseryServer.Service;

import com.app.nurseryServer.Repo.WishlistRepo;
import com.app.nurseryServer.Repo.ProductRepo;
import com.app.nurseryServer.model.Wishlist;
import com.app.nurseryServer.model.Product;
import com.app.nurseryServer.model.User;
import org.springframework.stereotype.Service;
import jakarta.transaction.Transactional;

import java.util.Optional;
import java.util.UUID;

@Service
@Transactional
public class WishlistService {

    private final WishlistRepo wishlistRepo;
    private final ProductRepo productRepo;

    public WishlistService(WishlistRepo wishlistRepo, ProductRepo productRepo) {
        this.wishlistRepo = wishlistRepo;
        this.productRepo = productRepo;
    }

    public Wishlist getOrCreateWishlist(User user) {
        Optional<Wishlist> existingWishlist = wishlistRepo.findByUserId(user.getUserId());
        if (existingWishlist.isPresent()) {
            return existingWishlist.get();
        }
        Wishlist wishlist = new Wishlist();
        wishlist.setUser(user);
        return wishlistRepo.save(wishlist);
    }

    // ✅ Add to wishlist with product validation
    public void addToWishlistWithValidation(String userId, String productId) {
        Wishlist wishlist = wishlistRepo.findByUserId(userId)
                .orElseThrow(() -> new RuntimeException("Wishlist not found"));
        
        // Validate product exists
        Product product = productRepo.findByProductId(productId)
                .orElseThrow(() -> new RuntimeException("Product not found: " + productId));
        
        if (!wishlist.getProducts().contains(product)) {
            wishlist.getProducts().add(product);
            wishlistRepo.save(wishlist);
        }
    }

    public void addToWishlist(String userId, String productId) {
        Wishlist wishlist = wishlistRepo.findByUserId(userId)
                .orElseThrow(() -> new RuntimeException("Wishlist not found"));
        Product product = productRepo.findByProductId(productId)
                .orElseThrow(() -> new RuntimeException("Product not found: " + productId));
        
        if (!wishlist.getProducts().contains(product)) {
            wishlist.getProducts().add(product);
            wishlistRepo.save(wishlist);
        }
    }

    // ✅ Remove from wishlist with product validation  
    public void removeFromWishlistWithValidation(String userId, String productId) {
        Wishlist wishlist = wishlistRepo.findByUserId(userId)
                .orElseThrow(() -> new RuntimeException("Wishlist not found"));
        
        // Validate product exists
        Product product = productRepo.findByProductId(productId)
                .orElseThrow(() -> new RuntimeException("Product not found: " + productId));
        
        wishlist.getProducts().remove(product);
        wishlistRepo.save(wishlist);
    }

    public void removeFromWishlist(String userId, String productId) {
        Wishlist wishlist = wishlistRepo.findByUserId(userId)
                .orElseThrow(() -> new RuntimeException("Wishlist not found"));
        Product product = productRepo.findByProductId(productId)
                .orElseThrow(() -> new RuntimeException("Product not found: " + productId));
        
        wishlist.getProducts().remove(product);
        wishlistRepo.save(wishlist);
    }

    public Wishlist getWishlist(String userId) {
        return wishlistRepo.findByUserId(userId)
                .orElseThrow(() -> new RuntimeException("Wishlist not found"));
    }

    public void clearWishlist(String userId) {
        Wishlist wishlist = getWishlist(userId);
        wishlist.getProducts().clear();
        wishlistRepo.save(wishlist);
    }
}
