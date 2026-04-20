package com.app.nurseryServer.controller;

import com.app.nurseryServer.Service.WishlistService;
import com.app.nurseryServer.Service.ProductService;
import com.app.nurseryServer.dto.WishlistResponse;
import com.app.nurseryServer.model.Product;
import com.app.nurseryServer.model.Wishlist;
import com.app.nurseryServer.model.MyUserDetails;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/wishlist")
public class WishlistController {

    private final WishlistService wishlistService;
    private final ProductService productService;

    public WishlistController(WishlistService wishlistService, ProductService productService) {
        this.wishlistService = wishlistService;
        this.productService = productService;
    }

    @GetMapping
    public ResponseEntity<?> getWishlist(@AuthenticationPrincipal MyUserDetails userDetails) {
        if (userDetails == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("User not authenticated");
        }
        try {
            Wishlist wishlist = wishlistService.getWishlist(userDetails.getUser().getUserId());
            return ResponseEntity.ok(toWishlistResponse(wishlist));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/add/{productId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<?> addToWishlist(
            @PathVariable String productId,
            @AuthenticationPrincipal MyUserDetails userDetails) {
        if (userDetails == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("User not authenticated");
        }
        try {
            // ✅ Service handles product validation and wishlist addition
            wishlistService.addToWishlistWithValidation(userDetails.getUser().getUserId(), productId);
            return ResponseEntity.ok(Map.of("message", "Product added to wishlist"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @DeleteMapping("/remove/{productId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<?> removeFromWishlist(
            @PathVariable String productId,
            @AuthenticationPrincipal MyUserDetails userDetails) {
        if (userDetails == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("User not authenticated");
        }
        try {
            // ✅ Service handles product validation and wishlist removal
            wishlistService.removeFromWishlistWithValidation(userDetails.getUser().getUserId(), productId);
            return ResponseEntity.ok(Map.of("message", "Product removed from wishlist"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @DeleteMapping("/clear")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<?> clearWishlist(@AuthenticationPrincipal MyUserDetails userDetails) {
        if (userDetails == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("User not authenticated");
        }
        try {
            wishlistService.clearWishlist(userDetails.getUser().getUserId());
            return ResponseEntity.ok(Map.of("message", "Wishlist cleared"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    private WishlistResponse toWishlistResponse(Wishlist wishlist) {
        return new WishlistResponse(
                wishlist.getWishlistId(),
                wishlist.getUser().getUserId(),
                wishlist.getProducts().stream()
                        .map(Product::getProductId)
                        .collect(Collectors.toList()),
                wishlist.getCreatedAt()
        );
    }
}
