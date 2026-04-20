package com.app.nurseryServer.dto;

public record ProductImageResponse(
        String imageId,
        String imageName,
        String type,
        String imageUrl
) {
}
