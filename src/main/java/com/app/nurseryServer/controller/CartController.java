package com.app.nurseryServer.controller;

import com.app.nurseryServer.Service.CartService;
import com.app.nurseryServer.Service.ProductService;
import com.app.nurseryServer.dto.AddToCartRequest;
import com.app.nurseryServer.dto.CartResponse;
import com.app.nurseryServer.dto.CartItemResponse;
import com.app.nurseryServer.dto.UpdateCartItemQuantityRequest;
import com.app.nurseryServer.model.Cart;
import com.app.nurseryServer.model.MyUserDetails;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/cart")
public class CartController {

    private final CartService cartService;
    private final ProductService productService;

    public CartController(CartService cartService, ProductService productService) {
        this.cartService = cartService;
        this.productService = productService;
    }

    @GetMapping
    public ResponseEntity<?> getCart(@AuthenticationPrincipal MyUserDetails userDetails) {
        if (userDetails == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("User not authenticated");
        }
        try {
            Cart cart = cartService.getOrCreateCart(userDetails.getUser());
            CartResponse response = convertCartToResponse(cart);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/add")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<?> addToCart(
            @Valid @RequestBody AddToCartRequest request,
            @AuthenticationPrincipal MyUserDetails userDetails) {
        if (userDetails == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("User not authenticated");
        }
        try {
            // Fetch product by productId to verify it exists (surrogate key lookup)
            productService.getProductByProductId(request.productId());
            
            Cart cart = cartService.getOrCreateCart(userDetails.getUser());
            cartService.addToCart(cart.getId(), request.productId(), request.quantity());
            return ResponseEntity.ok(Map.of("message", "Product added to cart"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PreAuthorize("isAuthenticated()")
    @DeleteMapping("/remove/{productId}")
    public ResponseEntity<?> removeFromCart(
            @PathVariable String productId,
            @AuthenticationPrincipal MyUserDetails userDetails) {
        if (userDetails == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("User not authenticated");
        }
        try {
            Cart cart = cartService.getOrCreateCart(userDetails.getUser());
            cartService.removeFromCart(cart.getId(), productId);
            return ResponseEntity.ok(Map.of("message", "Product removed from cart"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PreAuthorize("isAuthenticated()")
    @PutMapping("/item/{cartItemId}")
    public ResponseEntity<?> updateCartItemQuantity(
            @PathVariable String cartItemId,
            @Valid @RequestBody UpdateCartItemQuantityRequest request,
            @AuthenticationPrincipal MyUserDetails userDetails) {
        if (userDetails == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("User not authenticated");
        }
        try {
            String userId = userDetails.getUser().getUserId();
            // Verify ownership before updating
            cartService.verifyCartItemOwnership(cartItemId, userId);
            
            cartService.updateCartItemQuantity(cartItemId, request.quantity());
            return ResponseEntity.ok(Map.of("message", "Cart item updated"));
        } catch (RuntimeException e) {
            if (e.getMessage().contains("Unauthorized")) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", e.getMessage()));
            }
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PreAuthorize("isAuthenticated()")
    @DeleteMapping("/clear")
    public ResponseEntity<?> clearCart(@AuthenticationPrincipal MyUserDetails userDetails) {
        if (userDetails == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("User not authenticated");
        }
        try {
            Cart cart = cartService.getOrCreateCart(userDetails.getUser());
            cartService.clearCart(cart.getId());
            return ResponseEntity.ok(Map.of("message", "Cart cleared"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    private CartResponse convertCartToResponse(Cart cart) {
        var items = cart.getItems().stream()
                .map(item -> new CartItemResponse(
                        item.getCartItemId(),
                        item.getProduct().getProductId(),
                        item.getQuantity(),
                        item.getProduct().getName(),
                        item.getProduct().getPrice()
                ))
                .collect(Collectors.toList());
        
        return new CartResponse(cart.getCartId(), cart.getUser().getUserId(), items);
    }
}
