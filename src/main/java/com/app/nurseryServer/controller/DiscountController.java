package com.app.nurseryServer.controller;

import com.app.nurseryServer.Service.DiscountService;
import com.app.nurseryServer.dto.DiscountApplyRequest;
import com.app.nurseryServer.dto.DiscountCreateRequest;
import com.app.nurseryServer.dto.DiscountResponse;
import com.app.nurseryServer.dto.DiscountUpdateRequest;
import com.app.nurseryServer.model.Discount;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/discounts")
public class DiscountController {

    private final DiscountService discountService;

    public DiscountController(DiscountService discountService) {
        this.discountService = discountService;
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> createDiscount(@Valid @RequestBody DiscountCreateRequest request) {
        try {
            //   Service handles validation of percentage and expiry date
            Discount discount = discountService.createDiscountWithValidation(request.code(), request.percentage(), request.expiryDate());
            return ResponseEntity.status(HttpStatus.CREATED).body(toDiscountResponse(discount));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping
    public ResponseEntity<?> getAllDiscounts() {
        try {
            return ResponseEntity.ok(discountService.getAllDiscounts().stream()
                    .map(this::toDiscountResponse).collect(Collectors.toList()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/{code}")
    public ResponseEntity<?> getDiscountByCode(@PathVariable String code) {
        try {
            Discount discount = discountService.getDiscountByCode(code);
            return ResponseEntity.ok(toDiscountResponse(discount));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/apply")
    public ResponseEntity<?> applyDiscount(@Valid @RequestBody DiscountApplyRequest request) {
        try {
            Double discountedPrice = discountService.applyDiscount(request.code(), request.price().doubleValue());
            return ResponseEntity.ok(Map.of("originalPrice", request.price(), "discountedPrice", discountedPrice));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> updateDiscount(
            @PathVariable UUID id,
            @Valid @RequestBody DiscountUpdateRequest request) {
        try {
            //   Service handles validation of percentage and expiry date
            Discount discount = discountService.updateDiscountWithValidation(id, request.percentage(), request.expiryDate(), request.isActive());
            return ResponseEntity.ok(toDiscountResponse(discount));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> deleteDiscount(@PathVariable UUID id) {
        try {
            discountService.deleteDiscount(id);
            return ResponseEntity.ok(Map.of("message", "Discount deleted successfully"));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", e.getMessage()));
        }
    }

    private DiscountResponse toDiscountResponse(Discount discount) {
        return new DiscountResponse(
                discount.getDiscountId(),
                discount.getCode(),
                discount.getDiscountPercentage(),
                discount.getExpiryDate(),
                discount.getIsActive()
        );
    }
}
