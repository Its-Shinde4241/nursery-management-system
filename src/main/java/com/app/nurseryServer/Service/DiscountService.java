package com.app.nurseryServer.Service;

import com.app.nurseryServer.Repo.DiscountRepo;
import com.app.nurseryServer.model.Discount;
import org.springframework.stereotype.Service;
import jakarta.transaction.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class DiscountService {

    private final DiscountRepo discountRepo;

    public DiscountService(DiscountRepo discountRepo) {
        this.discountRepo = discountRepo;
    }

    // ✅ Create discount with validation
    public Discount createDiscountWithValidation(String code, Double percentage, LocalDate expiryDate) {
        // Validate percentage
        if (percentage == null || percentage <= 0 || percentage > 100) {
            throw new RuntimeException("Discount percentage must be between 0 and 100");
        }

        // Validate expiry date
        if (expiryDate == null || expiryDate.isBefore(LocalDate.now())) {
            throw new RuntimeException("Expiry date must be in the future");
        }

        // Check duplicate code
        if (discountRepo.existsByCode(code)) {
            throw new RuntimeException("Discount code '" + code + "' already exists");
        }

        Discount discount = new Discount();
        discount.setCode(code);
        discount.setDiscountPercentage(percentage);
        discount.setExpiryDate(expiryDate);
        discount.setIsActive(true);
        return discountRepo.save(discount);
    }

    public Discount createDiscount(String code, Double percentage, LocalDate expiryDate) {
        if (discountRepo.existsByCode(code)) {
            throw new RuntimeException("Discount code '" + code + "' already exists");
        }
        Discount discount = new Discount();
        discount.setCode(code);
        discount.setDiscountPercentage(percentage);
        discount.setExpiryDate(expiryDate);
        discount.setIsActive(true);
        return discountRepo.save(discount);
    }

    public Discount getDiscountByCode(String code) {
        return discountRepo.findByCode(code)
                .orElseThrow(() -> new RuntimeException("Discount code not found: " + code));
    }

    public List<Discount> getAllDiscounts() {
        return discountRepo.findAll();
    }

    public Double applyDiscount(String code, Double price) {
        Discount discount = getDiscountByCode(code);
        if (!discount.getIsActive()) {
            throw new RuntimeException("Discount code '" + code + "' is not active");
        }
        if (discount.getExpiryDate().isBefore(LocalDate.now())) {
            throw new RuntimeException("Discount code '" + code + "' has expired");
        }
        return price - (price * discount.getDiscountPercentage() / 100);
    }

    // ✅ Update discount with validation
    public Discount updateDiscountWithValidation(UUID id, Double percentage, LocalDate expiryDate, Boolean isActive) {
        Discount discount = discountRepo.findById(id)
                .orElseThrow(() -> new RuntimeException("Discount not found"));

        // Validate percentage if provided
        if (percentage != null && (percentage <= 0 || percentage > 100)) {
            throw new RuntimeException("Discount percentage must be between 0 and 100");
        }

        // Validate expiry date if provided
        if (expiryDate != null && expiryDate.isBefore(LocalDate.now())) {
            throw new RuntimeException("Expiry date must be in the future");
        }

        if (percentage != null) {
            discount.setDiscountPercentage(percentage);
        }
        if (expiryDate != null) {
            discount.setExpiryDate(expiryDate);
        }
        if (isActive != null) {
            discount.setIsActive(isActive);
        }

        return discountRepo.save(discount);
    }

    public Discount updateDiscount(UUID id, Double percentage, LocalDate expiryDate, Boolean isActive) {
        Discount discount = discountRepo.findById(id)
                .orElseThrow(() -> new RuntimeException("Discount not found"));
        discount.setDiscountPercentage(percentage);
        discount.setExpiryDate(expiryDate);
        discount.setIsActive(isActive);
        return discountRepo.save(discount);
    }

    public void deleteDiscount(UUID id) {
        if (!discountRepo.existsById(id)) {
            throw new RuntimeException("Discount not found");
        }
        discountRepo.deleteById(id);
    }
}
