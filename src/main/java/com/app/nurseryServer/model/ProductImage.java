package com.app.nurseryServer.model;

import jakarta.persistence.*;
import lombok.*;
import com.fasterxml.jackson.annotation.JsonIgnore;

import java.util.UUID;

@Entity
@Table(name = "product_images")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProductImage {

    @Id
    @GeneratedValue
    private UUID id;

    // surrogate key for business logic
    @Column(nullable = false, unique = true, updatable = false)
    private String imageId;

    private String imageName;
    private String type;

    @Column(nullable = false)
    private String imageUrl;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id", referencedColumnName = "id", nullable = false)
    @JsonIgnore
    private Product product;

    @PrePersist
    public void generateImageId() {
        if (this.imageId == null) {
            this.imageId = UUID.randomUUID().toString();
        }
    }
}
