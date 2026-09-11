package com.app.nurseryServer.controller;

import com.app.nurseryServer.Service.CategoryService;
import com.app.nurseryServer.Service.ProductService;
import com.app.nurseryServer.dto.*;
import com.app.nurseryServer.model.Product;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService productService;
    private final CategoryService categoryService;

    public ProductController(ProductService productService, CategoryService categoryService) {
        this.productService = productService;
        this.categoryService = categoryService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> createProduct(@Valid @ModelAttribute ProductCreateRequest request) {
        try {
            // Service handles ALL validation, enum conversion, category lookup, and image upload
            Product createdProduct = productService.createProductWithImages(
                    request.name(),
                    request.description(),
                    request.price(),
                    request.taxRate(),
                    request.taxCategory(),
                    request.stockQuantity(),
                    request.status(),
                    request.categoryId(),
                    request.images()
            );
            return ResponseEntity.status(HttpStatus.CREATED).body(convertProductToResponse(createdProduct));
        } catch (IOException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to upload images: " + e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping
    public ResponseEntity<?> getAllProducts(Pageable pageable) {
        try {
            Page<Product> products = productService.getAllProducts(pageable);
            return ResponseEntity.ok(products.map(this::convertProductToResponse));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/{productId}")
    public ResponseEntity<?> getProductById(@PathVariable String productId) {
        try {
            Product product = productService.getProductByProductId(productId);
            ProductResponse response = convertProductToResponse(product);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/{productId}/images")
    public ResponseEntity<?> getProductImages(@PathVariable String productId) {
        try {
            // First fetch product to verify it exists
            Product product = productService.getProductByProductId(productId);
            List<ProductImageResponse> images = productService.getProductImages(product.getId()).stream()
                    .map(img -> new ProductImageResponse(img.getImageId(), img.getImageName(), img.getType(), img.getImageUrl()))
                    .collect(Collectors.toList());
            return ResponseEntity.ok(images);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", e.getMessage()));
        }
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/{productId}/images")
    public ResponseEntity<?> uploadProductImages(
            @PathVariable String productId,
            @RequestParam("images") MultipartFile[] images) {
        try {
            if (images == null || images.length == 0) {
                return ResponseEntity.badRequest().body("No images provided");
            }
            // First fetch product to verify it exists
            Product product = productService.getProductByProductId(productId);
            productService.uploadProductImages(product.getId(), images);
            return ResponseEntity.ok(Map.of("message", "Images uploaded successfully"));
        } catch (IOException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Failed to upload images: " + e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/images")
    public ResponseEntity<?> deleteProductImages(@RequestBody List<String> imageUrls) {
        try {
            productService.deleteProductImages(imageUrls);
            return ResponseEntity.ok(Map.of("message", "Images deleted successfully"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/category/{categoryId}")
    public ResponseEntity<?> getProductsByCategory(@PathVariable String categoryId, Pageable pageable) {
        try {
            categoryService.getCategoryByCategoryId(categoryId);
            Page<Product> products = productService.getProductsByCategory(categoryId, pageable);
            return ResponseEntity.ok(products.map(this::convertProductToResponse));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/status/{status}")
    public ResponseEntity<?> getProductsByStatus(@PathVariable String status, Pageable pageable) {
        try {
            ProductStatus productStatus = ProductStatus.valueOf(status.toUpperCase());
            Page<Product> products = productService.getProductsByStatus(productStatus, pageable);
            return ResponseEntity.ok(products.map(this::convertProductToResponse));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/{productId}")
    public ResponseEntity<?> updateProduct(@PathVariable String productId, @Valid @RequestBody ProductUpdateRequest request) {
        try {
            // Fetch product by productId, then delegate to service which handles validation
            Product existingProduct = productService.getProductByProductId(productId);
            Product updatedProduct = productService.updateProductWithValidation(existingProduct.getId(), request);
            return ResponseEntity.ok(convertProductToResponse(updatedProduct));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("error", e.getMessage()));
        }
    }

    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/{productId}")
    public ResponseEntity<?> deleteProduct(@PathVariable String productId) {
        try {
            // Fetch product by productId to get the internal ID
            Product product = productService.getProductByProductId(productId);
            productService.deleteProduct(product.getId());
            return ResponseEntity.ok(Map.of("message", "Product deleted successfully"));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", e.getMessage()));
        }
    }

    private ProductResponse convertProductToResponse(Product product) {
        List<ProductImageResponse> images = product.getImages().stream()
                .map(img -> new ProductImageResponse(img.getImageId(), img.getImageName(), img.getType(), img.getImageUrl()))
                .collect(Collectors.toList());

        return new ProductResponse(
                product.getProductId(),
                product.getName(),
                product.getDescription(),
                product.getPrice(),
                product.getTaxRate(),
                product.getTaxCategory(),
                product.getStockQuantity(),
                product.getCategory().getCategoryId(),
                images,
                product.getStatus()
        );
    }
}
