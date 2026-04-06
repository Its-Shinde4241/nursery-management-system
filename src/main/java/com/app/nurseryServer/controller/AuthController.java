package com.app.nersuryServer.controller;

import com.app.nersuryServer.Service.FileStorageService;
import com.app.nersuryServer.Service.JwtService;
import com.app.nersuryServer.Service.UserService;
import com.app.nersuryServer.dto.LoginRequest;
import com.app.nersuryServer.dto.RegisterRequest;
import com.app.nersuryServer.dto.UserResponse;
import com.app.nersuryServer.model.MyUserDetails;
import com.app.nersuryServer.model.User;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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

    AuthController(UserService userService, JwtService jwtService, AuthenticationManager authenticationManager, FileStorageService fileStorageService) {
        this.userService = userService;
        this.jwtService = jwtService;
        this.authenticationManager = authenticationManager;
        this.fileStorageService = fileStorageService;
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
    public ResponseEntity<?> register(@RequestBody RegisterRequest registerRequest) {
        User user;
        try {
            if (userService.findByEmail(registerRequest.email()).isPresent()) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("User already exists with email: " + registerRequest.email());
            }
            user = userService.createUser(registerRequest.email(), registerRequest.password(), registerRequest.name());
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

    @PutMapping(value = "/user/update", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> updateUser(
            @RequestPart(value = "name", required = false) String name,
            @RequestPart(value = "profileImage", required = false) MultipartFile profileImage,
            @AuthenticationPrincipal MyUserDetails userDetails) {

        if (userDetails == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("User not authenticated");
        }

        try {
            User user = userService.findByEmail(userDetails.getUsername())
                    .orElseThrow(() -> new RuntimeException("User not found"));

            // Update name if provided
            if (name != null && !name.isBlank()) {
                user.setName(name);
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
