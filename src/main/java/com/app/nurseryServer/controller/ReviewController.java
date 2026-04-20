package com.app.nurseryServer.controller;

import com.app.nurseryServer.Service.ReviewService;
import com.app.nurseryServer.Service.ProductService;
import com.app.nurseryServer.dto.ReviewCreateRequest;
import com.app.nurseryServer.dto.ReviewResponse;
import com.app.nurseryServer.dto.ReviewUpdateRequest;
import com.app.nurseryServer.model.Product;
import com.app.nurseryServer.model.Review;
import com.app.nurseryServer.model.MyUserDetails;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/reviews")
public class ReviewController {

    private final ReviewService reviewService;
    private final ProductService productService;

    public ReviewController(ReviewService reviewService, ProductService productService) {
        this.reviewService = reviewService;
        this.productService = productService;
    }

    @PostMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<?> createReview(
            @RequestBody ReviewCreateRequest request,
            @AuthenticationPrincipal MyUserDetails userDetails) {
        try {
            if (userDetails == null) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("User not authenticated");
            }
            
            // ✅ Service handles product lookup, validation, and review creation
            Review createdReview = reviewService.createReviewWithValidation(
                    userDetails.getUser(),
                    request.productId(),
                    request.rating(),
                    request.comment()
            );
            return ResponseEntity.status(HttpStatus.CREATED).body(toReviewResponse(createdReview));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/product/{productId}")
    public ResponseEntity<?> getProductReviews(@PathVariable UUID productId) {
        try {
            return ResponseEntity.ok(reviewService.getProductReviews(productId).stream()
                    .map(this::toReviewResponse).collect(Collectors.toList()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/user/{userId}")
    public ResponseEntity<?> getUserReviews(@PathVariable String userId) {
        try {
            return ResponseEntity.ok(reviewService.getUserReviews(userId).stream()
                    .map(this::toReviewResponse).collect(Collectors.toList()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> getReviewById(@PathVariable UUID id) {
        try {
            Review review = reviewService.getReviewById(id);
            return ResponseEntity.ok(toReviewResponse(review));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", e.getMessage()));
        }
    }

    @PreAuthorize("isAuthenticated()")
    @PutMapping("/{id}")
    public ResponseEntity<?> updateReview(
            @PathVariable UUID id,
            @RequestBody ReviewUpdateRequest request) {
        try {
            Review updatedReview = reviewService.updateReview(id, request.rating(), request.comment());
            return ResponseEntity.ok(toReviewResponse(updatedReview));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PreAuthorize("isAuthenticated()")
    @DeleteMapping("/{id}")
    public ResponseEntity<?> deleteReview(@PathVariable UUID id) {
        try {
            reviewService.deleteReview(id);
            return ResponseEntity.ok(Map.of("message", "Review deleted successfully"));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", e.getMessage()));
        }
    }

    private ReviewResponse toReviewResponse(Review review) {
        return new ReviewResponse(
                review.getReviewId(),
                review.getUser().getUserId(),
                review.getProduct().getProductId(),
                review.getRating(),
                review.getComment(),
                review.getCreatedAt()
        );
    }
}
