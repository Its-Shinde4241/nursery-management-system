package com.app.nurseryServer.Service;

import com.app.nurseryServer.Repo.WishlistRepo;
import com.app.nurseryServer.Repo.ProductRepo;
import com.app.nurseryServer.Repo.UserRepo;
import com.app.nurseryServer.model.Wishlist;
import com.app.nurseryServer.model.Product;
import com.app.nurseryServer.model.User;
import org.springframework.stereotype.Service;
import jakarta.transaction.Transactional;

import java.util.Optional;

@Service
@Transactional
public class WishlistService {

    private final WishlistRepo wishlistRepo;
    private final ProductRepo productRepo;
    private final UserRepo userRepo;

    public WishlistService(WishlistRepo wishlistRepo, ProductRepo productRepo, UserRepo userRepo) {
        this.wishlistRepo = wishlistRepo;
        this.productRepo = productRepo;
        this.userRepo = userRepo;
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

    public void addToWishlist(String userId, String productId) {
        Wishlist wishlist = getOrCreateWishlistByUserId(userId);
        Product product = productRepo.findByProductId(productId)
                .orElseThrow(() -> new RuntimeException("Product not found: " + productId));

        if (!wishlist.getProducts().contains(product)) {
            wishlist.getProducts().add(product);
            wishlistRepo.save(wishlist);
        }
    }

    public void removeFromWishlist(String userId, String productId) {
        Wishlist wishlist = getOrCreateWishlistByUserId(userId);
        Product product = productRepo.findByProductId(productId)
                .orElseThrow(() -> new RuntimeException("Product not found: " + productId));

        wishlist.getProducts().remove(product);
        wishlistRepo.save(wishlist);
    }

    public Wishlist getWishlist(String userId) {
        return getOrCreateWishlistByUserId(userId);
    }

    public void clearWishlist(String userId) {
        Wishlist wishlist = getWishlist(userId);
        wishlist.getProducts().clear();
        wishlistRepo.save(wishlist);
    }

    private Wishlist getOrCreateWishlistByUserId(String userId) {
        return wishlistRepo.findByUserId(userId).orElseGet(() -> {
            User user = userRepo.findByUserId(userId)
                    .orElseThrow(() -> new RuntimeException("User not found for wishlist creation: " + userId));
            Wishlist newWishlist = new Wishlist();
            newWishlist.setUser(user);
            return wishlistRepo.save(newWishlist);
        });
    }
}
