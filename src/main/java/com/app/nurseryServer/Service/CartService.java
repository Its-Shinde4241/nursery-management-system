package com.app.nurseryServer.Service;

import com.app.nurseryServer.Repo.CartRepo;
import com.app.nurseryServer.Repo.CartItemRepo;
import com.app.nurseryServer.Repo.ProductRepo;
import com.app.nurseryServer.model.Cart;
import com.app.nurseryServer.model.CartItem;
import com.app.nurseryServer.model.Product;
import com.app.nurseryServer.model.User;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;
import jakarta.transaction.Transactional;

import java.util.Optional;
import java.util.UUID;

@Service
@Transactional
public class CartService {

    private final CartRepo cartRepo;
    private final CartItemRepo cartItemRepo;
    private final ProductRepo productRepo;

    public CartService(CartRepo cartRepo, CartItemRepo cartItemRepo, ProductRepo productRepo) {
        this.cartRepo = cartRepo;
        this.cartItemRepo = cartItemRepo;
        this.productRepo = productRepo;
    }

    public Cart getOrCreateCart(User user) {
        Optional<Cart> existingCart = cartRepo.findByUserId(user.getUserId());
        if (existingCart.isPresent()) {
            return existingCart.get();
        }
        Cart cart = new Cart();
        cart.setUser(user);
        return cartRepo.save(cart);
    }

    public Cart getCart(@NonNull UUID cartId) {
        return cartRepo.findById(cartId)
                .orElseThrow(() -> new RuntimeException("Cart not found"));
    }

    // Verify that user owns the cart item
    public void verifyCartItemOwnership(@NonNull String cartItemId, String userId) {
        CartItem item = cartItemRepo.findByCartItemId(cartItemId)
                .orElseThrow(() -> new RuntimeException("Cart item not found"));
        if (!item.getCart().getUser().getUserId().equals(userId)) {
            throw new RuntimeException("Unauthorized: This cart item does not belong to you");
        }
    }

    public void addToCart(@NonNull UUID cartId, @NonNull String productId, Integer quantity) {
        Cart cart = getCart(cartId);
        Product product = productRepo.findByProductId(productId)
                .orElseThrow(() -> new RuntimeException("Product not found: " + productId));

        Optional<CartItem> existingItem = cartItemRepo.findByCartIdAndProductId(cartId, product.getId());

        CartItem item;
        if (existingItem.isPresent()) {
            item = existingItem.get();
            item.setQuantity(item.getQuantity() + quantity);
        } else {
            item = new CartItem();
            item.setCart(cart);
            item.setProduct(product);
            item.setQuantity(quantity);
        }
        cartItemRepo.save(item);
    }

    public void removeFromCart(@NonNull UUID cartId, @NonNull String productId) {
        Product product = productRepo.findByProductId(productId)
                .orElseThrow(() -> new RuntimeException("Product not found: " + productId));
        Optional<CartItem> cartItem = cartItemRepo.findByCartIdAndProductId(cartId, product.getId());
        cartItem.ifPresent(cartItemRepo::delete);
    }

    public void updateCartItemQuantity(@NonNull String cartItemId, Integer quantity) {
        CartItem cartItem = cartItemRepo.findByCartItemId(cartItemId)
                .orElseThrow(() -> new RuntimeException("Cart item not found"));
        if (quantity <= 0) {
            cartItemRepo.delete(cartItem);
        } else {
            cartItem.setQuantity(quantity);
            cartItemRepo.save(cartItem);
        }
    }

    public void clearCart(UUID cartId) {
        cartItemRepo.deleteByCartId(cartId);
    }
}
