package com.app.nurseryServer.controller;

import com.app.nurseryServer.Service.FileStorageService;
import com.app.nurseryServer.Service.JwtService;
import com.app.nurseryServer.Service.UserService;
import com.app.nurseryServer.dto.LoginRequest;
import com.app.nurseryServer.dto.OAuthProfileCompletion;
import com.app.nurseryServer.dto.UpdateRequest;
import com.app.nurseryServer.dto.UserRequest;
import com.app.nurseryServer.dto.UserResponse;
import com.app.nurseryServer.model.MyUserDetails;
import com.app.nurseryServer.model.User;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final UserService userService;
    private final JwtService jwtService;
    private final FileStorageService fileStorageService;
    private final PasswordEncoder passwordEncoder;

    AuthController(UserService userService, JwtService jwtService, AuthenticationManager authenticationManager, FileStorageService fileStorageService, PasswordEncoder passwordEncoder) {
        this.userService = userService;
        this.jwtService = jwtService;
        this.authenticationManager = authenticationManager;
        this.fileStorageService = fileStorageService;
        this.passwordEncoder = passwordEncoder;
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginRequest loginRequest) {
        System.out.println("Attempting to authenticate user: " + loginRequest.email());
        try {
            Authentication authenticationRequest
                    = new UsernamePasswordAuthenticationToken(
                    loginRequest.email(),
                    loginRequest.password()
            );

            Authentication authenticationResponse
                    = this.authenticationManager.authenticate(authenticationRequest);

            MyUserDetails myUserDetails = (MyUserDetails) authenticationResponse.getPrincipal();
            User user = myUserDetails.getUser();

            String jwtToken = jwtService.generateToken(user);

            System.out.println("User " + user + " authenticated successfully.");

            Map<String, Object> response = new HashMap<>();
            response.put("token", jwtToken);
            response.put("user", userService.getUserResponse(user));
            response.put("message", "Login successful");
            return ResponseEntity.status(HttpStatus.OK).body(response);

        } catch (Exception e) {
            System.out.println("Authentication failed for user: " + loginRequest.email() + " Error: " + e.getMessage());
            Map<String, Object> response = new HashMap<>();
            response.put("message", "Invalid email or password");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(response);
        }
    }

    @PostMapping("/register")
    public ResponseEntity<?> register(@RequestBody UserRequest userRequest) {
        User user;
        try {
            if (userService.findByEmail(userRequest.email()).isPresent()) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("User already exists with email: " + userRequest.email());
            }
            user = userService.createUser(userRequest);
            String jwtToken = jwtService.generateToken(user);

            Map<String, Object> response = new HashMap<>();
            response.put("token", jwtToken);
            response.put("user", userService.getUserResponse(user));
            response.put("message", "Registration successful");

            return ResponseEntity.status(HttpStatus.CREATED).body(response);
        } catch (Exception e) {
            System.out.println("Registration failed: " + e.getMessage());
            Map<String, Object> response = new HashMap<>();
            response.put("message", "Registration failed: " + e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
        }
    }

    @GetMapping("/google/login")
    public void redirectToGoogle(HttpServletResponse response) throws IOException {
        response.sendRedirect("/oauth2/authorization/google");
    }

    @PostMapping("/complete-oauth-profile")
    public ResponseEntity<?> completeOAuthProfile(
            @RequestBody OAuthProfileCompletion request,
            @AuthenticationPrincipal MyUserDetails userDetails) {

        if (userDetails == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("User not authenticated");
        }

        try {
            User user = userService.findByEmail(userDetails.getUsername())
                    .orElseThrow(() -> new RuntimeException("User not found"));

            // Update phone number and address
            user.setPhoneNumber(request.phoneNumber());
            user.setAddress(request.address());
            user.setUpdatedAt(LocalDateTime.now());

            User updatedUser = userService.updateUser(user);
            Map<String, Object> response = new HashMap<>();
            response.put("message", "Profile completed successfully");
            response.put("user", userService.getUserResponse(updatedUser));

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            Map<String, Object> response = new HashMap<>();
            response.put("error", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }

    @PutMapping(value = "/user/update", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> updateUser(
            @RequestPart(value = "data", required = false) UpdateRequest updateRequest,
            @RequestPart(value = "profileImage", required = false) MultipartFile profileImage,
            @AuthenticationPrincipal MyUserDetails userDetails) {

        if (userDetails == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("User not authenticated");
        }

        try {
            User user = userService.findByEmail(userDetails.getUsername())
                    .orElseThrow(() -> new RuntimeException("User not found"));

            // Update fields if provided
            if (updateRequest != null) {
                if (updateRequest.name() != null && !updateRequest.name().isBlank()) {
                    user.setName(updateRequest.name());
                }

                if (updateRequest.password() != null && !updateRequest.password().isBlank()) {
                    String encodedPassword = passwordEncoder.encode(updateRequest.password());
                    user.setPassword(encodedPassword);
                }

                if (updateRequest.phoneNumber() != null && !updateRequest.phoneNumber().isBlank()) {
                    user.setPhoneNumber(updateRequest.phoneNumber());
                }

                if (updateRequest.address() != null && !updateRequest.address().isBlank()) {
                    user.setAddress(updateRequest.address());
                }

                if (updateRequest.dob() != null) {
                    user.setDob(updateRequest.dob());
                }

                if (updateRequest.gender() != null && !updateRequest.gender().isBlank()) {
                    user.setGender(updateRequest.gender());
                }
            }

            // Upload image to Supabase and update URL if provided
            if (profileImage != null && !profileImage.isEmpty()) {
                System.out.println("reached here ");
                String imageUrl = fileStorageService.storeProfileImage(profileImage, user.getUserId());
                System.out.println("saved image url: " + imageUrl);

                user.setProfileImageUrl(imageUrl);
            }

            user.setUpdatedAt(LocalDateTime.now());

            User updatedUser = userService.updateUser(user);
            Map<String, Object> response = new HashMap<>();
            UserResponse updatedUserResponse = userService.getUserResponse(updatedUser);
            response.put("message", "User updated successfully");
            response.put("user", updatedUserResponse);

            return ResponseEntity.ok(response);

        } catch (IllegalArgumentException e) {
            Map<String, Object> response = new HashMap<>();
            response.put("error", e.getMessage());
            return ResponseEntity.badRequest().body(response);
        } catch (Exception e) {
            Map<String, Object> response = new HashMap<>();
            response.put("error", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(response);
        }
    }

    @GetMapping("/me")
    public ResponseEntity<?> getCurrentUser(Authentication authentication) {

        if (authentication == null ||
                !authentication.isAuthenticated() ||
                authentication.getPrincipal().equals("anonymousUser")) {

            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("authenticated", false));
        }

        MyUserDetails principal = (MyUserDetails) authentication.getPrincipal();
        User user = principal.getUser();

        return ResponseEntity.ok(
                Map.of(
                        "authenticated", true,
                        "user", userService.getUserResponse(user)
                )
        );
    }


}
