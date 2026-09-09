package com.app.nurseryServer.Service;

import com.app.nurseryServer.Repo.ReviewRepo;
import com.app.nurseryServer.Repo.ProductRepo;
import com.app.nurseryServer.model.Review;
import com.app.nurseryServer.model.Product;
import com.app.nurseryServer.model.User;
import org.springframework.stereotype.Service;
import jakarta.transaction.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class ReviewService {

    private final ReviewRepo reviewRepo;
    private final ProductRepo productRepo;

    public ReviewService(ReviewRepo reviewRepo, ProductRepo productRepo) {
        this.reviewRepo = reviewRepo;
        this.productRepo = productRepo;
    }

    //   Create review with full validation and product lookup
    public Review createReviewWithValidation(User user, String productId, Integer rating, String comment) {
        // Validate rating
        if (rating < 1 || rating > 5) {
            throw new RuntimeException("Rating must be between 1 and 5");
        }

        // Fetch product by productId
        Product product = productRepo.findByProductId(productId)
                .orElseThrow(() -> new RuntimeException("Product not found: " + productId));

        // Check if user already reviewed this product
        if (reviewRepo.existsByProductIdAndUserId(product.getId(), user.getUserId())) {
            throw new RuntimeException("User has already reviewed this product");
        }

        // Create review
        Review review = new Review();
        review.setUser(user);
        review.setProduct(product);
        review.setRating(rating);
        review.setComment(comment);

        return reviewRepo.save(review);
    }

    public Review createReview(Review review) {
        if (reviewRepo.existsByProductIdAndUserId(review.getProduct().getId(), review.getUser().getUserId())) {
            throw new RuntimeException("User has already reviewed this product");
        }
        if (review.getRating() < 1 || review.getRating() > 5) {
            throw new RuntimeException("Rating must be between 1 and 5");
        }
        return reviewRepo.save(review);
    }

    public List<Review> getProductReviews(String productId) {
        return reviewRepo.findByProductProductId(productId);
    }

    public List<Review> getUserReviews(String userId) {
        return reviewRepo.findByUserId(userId);
    }

    public Review getReviewById(UUID id) {
        return reviewRepo.findById(id)
                .orElseThrow(() -> new RuntimeException("Review not found"));
    }

    public Review getReviewByReviewId(String reviewId) {
        return reviewRepo.findByReviewId(reviewId)
                .orElseThrow(() -> new RuntimeException("Review not found: " + reviewId));
    }

    public Review updateReview(UUID id, Integer rating, String comment) {
        Review review = getReviewById(id);
        if (rating < 1 || rating > 5) {
            throw new RuntimeException("Rating must be between 1 and 5");
        }
        review.setRating(rating);
        review.setComment(comment);
        return reviewRepo.save(review);
    }

    public void deleteReview(UUID id) {
        if (!reviewRepo.existsById(id)) {
            throw new RuntimeException("Review not found");
        }
        reviewRepo.deleteById(id);
    }
}
