package com.app.nurseryServer.Service;

import okhttp3.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

@Service
public class FileStorageService {

    @Value("${supabase.url}")
    private String supabaseUrl;

    @Value("${supabase.key}")
    private String supabaseKey;

    @Value("${supabase.bucket:complaint-images}")
    private String bucketName;


    long maxFileSize;

    FileStorageService() {
        this.maxFileSize = 5 * 1024 * 1024;
    }

    private final OkHttpClient httpClient = new OkHttpClient();
    private final List<String> allowedExtensions = List.of("jpg", "jpeg", "png", "webp");
    private final List<String> allowedMimeTypes = List.of("image/jpeg", "image/png", "image/webp");

    public List<String> storeFiles(MultipartFile[] files) {

        if (files == null || files.length == 0) {
            return Collections.emptyList();
        }

        List<CompletableFuture<String>> futures = new ArrayList<>();

        for (MultipartFile file : files) {

            CompletableFuture<String> future =
                    CompletableFuture.supplyAsync(() -> {

                        try {

                            validateFile(file);

                            String originalFilename = file.getOriginalFilename();

                            assert originalFilename != null;
                            String extension = originalFilename.substring(
                                    originalFilename.lastIndexOf(".")
                            );

                            String uniqueFilename =
                                    "products/" + UUID.randomUUID() + extension;

                            return uploadToSupabase(file, uniqueFilename);

                        } catch (Exception e) {
                            throw new RuntimeException(e);
                        }
                    });

            futures.add(future);
        }

        return futures.stream()
                .map(CompletableFuture::join)
                .toList();
    }

    public String storeProfileImage(MultipartFile file, String userId) throws IOException {
        validateFile(file);

        String originalFilename = file.getOriginalFilename();
        assert originalFilename != null;
        String fileExtension = originalFilename.substring(originalFilename.lastIndexOf("."));
        String uniqueFilename = "profile_" + userId + "_" + UUID.randomUUID() + fileExtension;

        return uploadToSupabase(file, uniqueFilename);
    }

    private String uploadToSupabase(MultipartFile file, String filename) throws IOException {
        String uploadUrl = supabaseUrl + "/storage/v1/object/" + bucketName + "/" + filename;

        String contentType = file.getContentType();
        if (contentType == null) {
            contentType = "image/jpeg";
        }

        RequestBody requestBody = RequestBody.create(
                file.getBytes(),
                MediaType.parse(contentType)
        );

        Request request = new Request.Builder()
                .url(uploadUrl)
                .post(requestBody)
                .addHeader("Authorization", "Bearer " + supabaseKey)
                .addHeader("Content-Type", contentType)
                .build();

        try (Response response = httpClient.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                String errorBody = response.body() != null ? response.body().string() : "No error details";
                throw new IOException("Failed to upload to Supabase: " + response.code() + " - " + response.message()
                        + " | Details: " + errorBody);
            }

            return supabaseUrl + "/storage/v1/object/public/" + bucketName + "/" + filename;
        }
    }

    public void deleteFromSupabase(String publicUrl) throws IOException {
        String objectPath = extractObjectPathFromPublicUrl(publicUrl);
        String deleteUrl = supabaseUrl + "/storage/v1/object/" + bucketName + "/" + objectPath;

        Request request = new Request.Builder()
                .url(deleteUrl)
                .delete()
                .addHeader("Authorization", "Bearer " + supabaseKey)
                .build();

        try (Response response = httpClient.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                String errorBody = response.body() != null ? response.body().string() : "No error details";
                throw new IOException("Failed to delete from Supabase: " + response.code() + " - " + response.message()
                        + " | Details: " + errorBody);
            }
        }
    }

    public void deleteFiles(List<String> publicUrls) throws IOException {
        List<String> objectPaths = publicUrls.stream().map(this::extractObjectPathFromPublicUrl).toList();
        if (objectPaths.isEmpty()) {
            return;
        }

        String deleteUrl = supabaseUrl + "/storage/v1/object/" + bucketName;

        MediaType jsonType = MediaType.parse("application/json");

        StringBuilder json = new StringBuilder();
        json.append("{\"prefixes\":[");

        for (int i = 0; i < objectPaths.size(); i++) {
            json.append("\"").append(objectPaths.get(i)).append("\"");

            if (i < objectPaths.size() - 1) {
                json.append(",");
            }
        }

        json.append("]}");

        RequestBody body = RequestBody.create(json.toString(), jsonType);

        Request request = new Request.Builder()
                .url(deleteUrl)
                .delete(body)
                .addHeader("Authorization", "Bearer " + supabaseKey)
                .addHeader("Content-Type", "application/json")
                .build();

        try (Response response = httpClient.newCall(request).execute()) {

            if (!response.isSuccessful()) {
                String errorBody = response.body() != null
                        ? response.body().string()
                        : "No error details";

                throw new IOException(
                        "Bulk delete failed: "
                                + response.code()
                                + " - "
                                + errorBody
                );
            }
        }
    }

    private String extractObjectPathFromPublicUrl(String publicUrl) {
        String prefix = supabaseUrl + "/storage/v1/object/public/" + bucketName + "/";
        if (!publicUrl.startsWith(prefix)) {
            throw new IllegalArgumentException("Invalid Supabase public URL");
        }
        return publicUrl.substring(prefix.length());
    }

    private void validateFile(MultipartFile file) {

        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("File is empty");
        }

        if (file.getSize() > maxFileSize) {
            throw new IllegalArgumentException(
                    "File size exceeds maximum limit of 5MB"
            );
        }

        String originalFilename = file.getOriginalFilename();

        if (originalFilename == null ||
                !isValidFileExtension(originalFilename)) {

            throw new IllegalArgumentException(
                    "Invalid file type. Allowed: jpg, jpeg, png, webp"
            );
        }

        String mimeType = file.getContentType();

        if (mimeType == null ||
                !allowedMimeTypes.contains(mimeType)) {

            throw new IllegalArgumentException(
                    "Invalid MIME type: " + mimeType
            );
        }
    }

    private boolean isValidFileExtension(String filename) {
        String extension = filename.substring(filename.lastIndexOf(".") + 1).toLowerCase();
        return allowedExtensions.contains(extension);
    }
}
