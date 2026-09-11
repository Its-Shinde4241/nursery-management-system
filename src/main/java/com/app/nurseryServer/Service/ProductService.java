package com.app.nurseryServer.Service;

import com.app.nurseryServer.Repo.ProductRepo;
import com.app.nurseryServer.Repo.ProductImageRepo;
import com.app.nurseryServer.Repo.CategoryRepo;
import com.app.nurseryServer.dto.ProductStatus;
import com.app.nurseryServer.dto.ProductUpdateRequest;
import com.app.nurseryServer.model.Product;
import com.app.nurseryServer.model.ProductImage;
import com.app.nurseryServer.model.Category;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import jakarta.transaction.Transactional;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class ProductService {

    private final ProductRepo productRepo;
    private final ProductImageRepo productImageRepo;
    private final CategoryRepo categoryRepo;
    private final FileStorageService fileStorageService;

    public ProductService(ProductRepo productRepo, ProductImageRepo productImageRepo, CategoryRepo categoryRepo, FileStorageService fileStorageService) {
        this.productRepo = productRepo;
        this.productImageRepo = productImageRepo;
        this.categoryRepo = categoryRepo;
        this.fileStorageService = fileStorageService;
    }

    // Create product with full validation and enum conversion
    public Product createProductWithImages(String name, String description, java.math.BigDecimal price,
                                           java.math.BigDecimal taxRate, String taxCategory,
                                           Integer stockQuantity, String statusStr, String categoryId,
                                           MultipartFile[] images) throws IOException {
        // Validate images
        if (images == null || images.length == 0) {
            throw new RuntimeException("At least one product image is required");
        }

        // Convert and validate status
        ProductStatus status = validateAndConvertStatus(statusStr);

        // Fetch and validate category
        Category category = validateCategory(categoryId);

        // Create product
        Product product = new Product();
        product.setName(name);
        product.setDescription(description);
        product.setPrice(price);
        product.setTaxRate(taxRate);
        product.setTaxCategory(taxCategory);
        product.setStockQuantity(stockQuantity);
        product.setStatus(status);
        product.setCategory(category);

        // Check duplicate name
        if (productRepo.existsByName(name)) {
            throw new RuntimeException("Product with name '" + name + "' already exists");
        }

        // Save product
        Product savedProduct = productRepo.save(product);

        // Upload images
        uploadProductImages(savedProduct.getId(), images);

        return savedProduct;
    }


    public Page<Product> getAllProducts(Pageable pageable) {
        return productRepo.findAll(pageable);
    }

    public Product getProductById(UUID id) {
        return productRepo.findById(id)
                .orElseThrow(() -> new RuntimeException("Product not found with id: " + id));
    }

    public Product getProductByProductId(String productId) {
        return productRepo.findByProductId(productId)
                .orElseThrow(() -> new RuntimeException("Product not found: " + productId));
    }

    public Page<Product> getProductsByCategory(String categoryId, Pageable pageable) {
        validateCategory(categoryId);
        return productRepo.findProductsByCategory(categoryRepo.findByCategoryId(categoryId).orElse(null), pageable);
    }

    public Page<Product> getProductsByStatus(ProductStatus status, Pageable pageable) {
        return productRepo.findByStatus(status, pageable);
    }

    // Update product with full validation and enum conversion
    public Product updateProductWithValidation(UUID id, ProductUpdateRequest request) {
        Product product = getProductById(id);

        if (request.name() != null) {
            if (!product.getName().equals(request.name()) &&
                    productRepo.existsByName(request.name())) {
                throw new RuntimeException("Product with name '" + request.name() + "' already exists");
            }
            product.setName(request.name());
        }

        if (request.description() != null) {
            product.setDescription(request.description());
        }

        if (request.price() != null) {
            product.setPrice(request.price());
        }
        if (request.taxRate() != null) {
            product.setTaxRate(request.taxRate());
        }
        if (request.taxCategory() != null) {
            product.setTaxCategory(request.taxCategory());
        }

        if (request.stockQuantity() != null) {
            product.setStockQuantity(request.stockQuantity());
        }

        if (request.status() != null) {
            product.setStatus(request.status());
        }

        if (request.categoryId() != null) {
            Category category = validateCategory(request.categoryId());
            product.setCategory(category);
        }

        return productRepo.save(product);
    }


    public void deleteProduct(UUID id) {
        if (!productRepo.existsById(id)) {
            throw new RuntimeException("Product not found with id: " + id);
        }
        productImageRepo.deleteByProductId(id);
        productRepo.deleteById(id);
    }

    public void uploadProductImages(UUID productId, MultipartFile[] images) throws IOException {
        Product product = getProductById(productId);
        List<String> imageUrls = fileStorageService.storeFiles(images);

        for (String imageUrl : imageUrls) {
            ProductImage productImage = new ProductImage();
            productImage.setImageUrl(imageUrl);
            productImage.setImageName(imageUrl.substring(imageUrl.lastIndexOf("/") + 1));
            productImage.setType("image");
            productImage.setProduct(product);
            productImageRepo.save(productImage);
        }
    }

    public void deleteProductImages(List<String> publicImageUrls) throws IOException {
        fileStorageService.deleteFiles(publicImageUrls);
        productImageRepo.deleteByImageUrlIn(publicImageUrls);
    }

    public List<ProductImage> getProductImages(UUID productId) {
        return productImageRepo.findByProductId(productId);
    }

    public void increaseStock(UUID productId, Integer quantity) {
        Product product = getProductById(productId);
        product.setStockQuantity(product.getStockQuantity() + quantity);
        productRepo.save(product);
    }

    // Validate and convert status string to enum
    private ProductStatus validateAndConvertStatus(String statusStr) {
        try {
            return ProductStatus.valueOf(statusStr.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new RuntimeException("Invalid status. Valid values: AVAILABLE, OUT_OF_STOCK, DISCONTINUED");
        }
    }

    // Validate category exists
    private Category validateCategory(String categoryId) {
        return categoryRepo.findByCategoryId(categoryId)
                .orElseThrow(() -> new RuntimeException("Category not found: " + categoryId));
    }
}
