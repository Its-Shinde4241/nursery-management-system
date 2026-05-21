package com.app.nurseryServer.controller;

import com.app.nurseryServer.Service.FileStorageService;
import com.app.nurseryServer.Service.JwtService;
import com.app.nurseryServer.Service.UserService;
import com.app.nurseryServer.dto.LoginRequest;
import com.app.nurseryServer.dto.OAuthProfileCompletion;
import com.app.nurseryServer.dto.Role;
import com.app.nurseryServer.dto.UpdateRequest;
import com.app.nurseryServer.dto.UserRequest;
import com.app.nurseryServer.dto.UserResponse;
import com.app.nurseryServer.model.MyUserDetails;
import com.app.nurseryServer.model.User;
import com.app.nurseryServer.utils.RateLimiter;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final Logger logger = LoggerFactory.getLogger(AuthController.class);

    private final AuthenticationManager authenticationManager;
    private final UserService userService;
    private final JwtService jwtService;
    private final FileStorageService fileStorageService;
    private final PasswordEncoder passwordEncoder;
    private final RateLimiter rateLimiter;

    AuthController(UserService userService, JwtService jwtService, AuthenticationManager authenticationManager,
                   FileStorageService fileStorageService, PasswordEncoder passwordEncoder, RateLimiter rateLimiter) {
        this.userService = userService;
        this.jwtService = jwtService;
        this.authenticationManager = authenticationManager;
        this.fileStorageService = fileStorageService;
        this.passwordEncoder = passwordEncoder;
        this.rateLimiter = rateLimiter;
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginRequest loginRequest) {
        // Check if account is locked
        if (userService.isAccountLocked(loginRequest.email())) {
            logger.warn("Login attempt on locked account");
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of(
                            "error", "Account is locked",
                            "message", "Your account has been locked due to too many failed login attempts. Please contact support."
                    ));
        }

        // Check rate limiting
        if (rateLimiter.isRateLimited(loginRequest.email())) {
            logger.warn("Rate limit exceeded");
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body(Map.of(
                            "error", "Too many failed login attempts",
                            "message", "Account temporarily locked. Please try again later."));
        }

        try {
            Authentication authenticationRequest = new UsernamePasswordAuthenticationToken(
                    loginRequest.email(),
                    loginRequest.password());

            Authentication authenticationResponse = this.authenticationManager.authenticate(authenticationRequest);

            MyUserDetails myUserDetails = (MyUserDetails) authenticationResponse.getPrincipal();
            User user = myUserDetails.getUser();

            String jwtToken = jwtService.generateToken(user);

            // Clear rate limit attempts on successful login
            rateLimiter.clearAttempts(loginRequest.email());

            logger.info("User {} authenticated successfully", user.getUserId());

            Map<String, Object> response = new HashMap<>();
            response.put("token", jwtToken);
            response.put("user", userService.getUserResponse(user));
            response.put("message", "Login successful");
            return ResponseEntity.status(HttpStatus.OK).body(response);

        } catch (Exception e) {
            // Record failed attempt
            rateLimiter.recordAttempt(loginRequest.email());

            int remainingAttempts = rateLimiter.getRemainingAttempts(loginRequest.email());
            logger.warn("Authentication failed (Remaining attempts: {})", remainingAttempts);

            // Lock account after max attempts reached
            if (remainingAttempts == 0) {
                userService.lockAccount(loginRequest.email());
            }

            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("message", "Invalid email or password");
            if (remainingAttempts == 0) {
                errorResponse.put("warning", "Account locked due to too many failed attempts");
            } else {
                errorResponse.put("remaining_attempts", remainingAttempts);
            }
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(errorResponse);
        }
    }

    @PostMapping("/register")
    public ResponseEntity<?> register(@Valid @RequestBody UserRequest userRequest) {
        User user;
        try {
            // Check rate limiting on register endpoint
            if (rateLimiter.isRateLimited("register:" + userRequest.email())) {
                logger.warn("Register rate limit exceeded for email: {}", userRequest.email());
                return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                        .body(Map.of(
                                "error", "Too many registration attempts",
                                "message", "Please try again later."
                        ));
            }

            if (userService.findByEmail(userRequest.email()).isPresent()) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                        .body("User already exists with email: " + userRequest.email());
            }
            user = userService.createUser(userRequest);
            String jwtToken = jwtService.generateToken(user);

            // Clear rate limit on successful registration
            rateLimiter.clearAttempts("register:" + userRequest.email());

            logger.info("User registered successfully: {}", user.getUserId());

            Map<String, Object> response = new HashMap<>();
            response.put("token", jwtToken);
            response.put("user", userService.getUserResponse(user));
            response.put("message", "Registration successful");

            return ResponseEntity.status(HttpStatus.CREATED).body(response);
        } catch (Exception e) {
            // Record failed registration attempt for rate limiting
            rateLimiter.recordAttempt("register:" + userRequest.email());
            logger.error("Registration failed for user");
            Map<String, Object> response = new HashMap<>();
            response.put("message", "Registration failed");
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
            Authentication authentication) {
        
        // ✅ Handle both JWT and OAuth2 authentication (same logic as /me)
        if (authentication == null || !authentication.isAuthenticated()) {
            logger.warn("Unauthorized attempt to complete OAuth profile");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "User not authenticated"));
        }

        User user = null;
        Object principal = authentication.getPrincipal();

        // Handle JWT authentication (MyUserDetails)
        if (principal instanceof MyUserDetails myUserDetails) {
            user = myUserDetails.getUser();
        }
        // Handle OAuth2/OIDC authentication
        else if (principal instanceof OidcUser oidcUser) {
            String email = oidcUser.getEmail();
            user = userService.findByEmail(email)
                    .orElseThrow(() -> new RuntimeException("User not found"));
        } else if (principal instanceof OAuth2User oauth2User) {
            String email = oauth2User.getAttribute("email");
            user = userService.findByEmail(email)
                    .orElseThrow(() -> new RuntimeException("User not found"));
        }

        if (user == null) {
            logger.error("Could not extract user from authentication");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "User not found"));
        }

        try {
            // Update phone number and address
            user.setPhoneNumber(request.phoneNumber());
            user.setAddress(request.address());
            user.setUpdatedAt(LocalDateTime.now());

            User updatedUser = userService.updateUser(user);
            Map<String, Object> response = new HashMap<>();
            response.put("message", "Profile completed successfully");
            response.put("user", userService.getUserResponse(updatedUser));

            logger.info("OAuth profile completed for user: {}", user.getUserId());
            return ResponseEntity.ok(response);

        } catch (Exception e) {
            logger.error("Error completing OAuth profile: {}", e.getMessage());
            Map<String, Object> response = new HashMap<>();
            response.put("error", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }

    @PutMapping(value = "/user/update", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> updateUser(
            @RequestPart(value = "data", required = false) UpdateRequest updateRequest,
            @RequestPart(value = "profileImage", required = false) MultipartFile profileImage,
            Authentication authentication) {

        try {
            // Handle both JWT and OAuth2 authentication
            if (authentication == null || !authentication.isAuthenticated()) {
                logger.warn("Unauthorized attempt to update user");
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(Map.of("error", "User not authenticated"));
            }

            User user = null;
            Object principal = authentication.getPrincipal();

            // Handle JWT authentication (MyUserDetails)
            if (principal instanceof MyUserDetails myUserDetails) {
                user = userService.findByEmail(myUserDetails.getUsername())
                        .orElseThrow(() -> new RuntimeException("User not found"));
            }
            // Handle OAuth2/OIDC authentication
            else if (principal instanceof OidcUser oidcUser) {
                String email = oidcUser.getEmail();
                user = userService.findByEmail(email)
                        .orElseThrow(() -> new RuntimeException("User not found"));
            } else if (principal instanceof OAuth2User oauth2User) {
                String email = oauth2User.getAttribute("email");
                user = userService.findByEmail(email)
                        .orElseThrow(() -> new RuntimeException("User not found"));
            }

            if (user == null) {
                logger.error("Could not extract user from authentication");
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(Map.of("error", "User not found"));
            }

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
                logger.debug("Uploading profile image for user: {}", user.getUserId());
                String imageUrl = fileStorageService.storeProfileImage(profileImage, user.getUserId());
                logger.debug("Profile image saved with URL: {}", imageUrl);
                user.setProfileImageUrl(imageUrl);
            }

            user.setUpdatedAt(LocalDateTime.now());

            User updatedUser = userService.updateUser(user);
            Map<String, Object> response = new HashMap<>();
            UserResponse updatedUserResponse = userService.getUserResponse(updatedUser);
            response.put("message", "User updated successfully");
            response.put("user", updatedUserResponse);

            logger.info("User {} updated successfully", user.getUserId());
            return ResponseEntity.ok(response);

        } catch (IllegalArgumentException e) {
            logger.error("Invalid argument while updating user: {}", e.getMessage());
            Map<String, Object> response = new HashMap<>();
            response.put("error", e.getMessage());
            return ResponseEntity.badRequest().body(response);
        } catch (Exception e) {
            logger.error("Error updating user: {}", e.getMessage());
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

        Object principal = authentication.getPrincipal();
        User user = null;

        // Handle JWT authentication (MyUserDetails)
        if (principal instanceof MyUserDetails myUserDetails) {
            user = myUserDetails.getUser();
        }
        // Handle OAuth2/OIDC authentication
        else if (principal instanceof OidcUser oidcUser) {
            String email = oidcUser.getEmail();
            user = userService.findByEmail(email)
                    .orElseThrow(() -> new RuntimeException("User not found"));
        } else if (principal instanceof OAuth2User oauth2User) {
            String email = oauth2User.getAttribute("email");
            user = userService.findByEmail(email)
                    .orElseThrow(() -> new RuntimeException("User not found"));
        }

        if (user == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("authenticated", false));
        }

        return ResponseEntity.ok(
                Map.of(
                        "authenticated", true,
                        "user", userService.getUserResponse(user)));
    }

    // Promote user to ADMIN (First admin promotion requires no auth, subsequent
    // require ADMIN role)
    @PostMapping("/promote-to-admin")
    public ResponseEntity<?> promoteToAdmin(
            @RequestBody Map<String, String> request,
            @AuthenticationPrincipal MyUserDetails userDetails) {
        try {
            String email = request.get("email");
            if (email == null || email.isBlank()) {
                return ResponseEntity.badRequest().body(Map.of("error", "Email is required"));
            }

            boolean hasAdmin = userService.hasAdminUsers();

            // Allow first admin promotion without authentication
            // After first admin exists, only admins can promote
            if (hasAdmin && userDetails == null) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(Map.of("error", "Only ADMIN users can promote other users to ADMIN"));
            }

            if (hasAdmin) {
                User currentUser = userDetails.getUser();
                if (!currentUser.getRoles().contains(Role.ADMIN)) {
                    return ResponseEntity.status(HttpStatus.FORBIDDEN)
                            .body(Map.of("error", "Only ADMIN users can promote other users"));
                }
            }

            User promotedUser = userService.promoteToAdmin(email);
            Map<String, Object> response = new HashMap<>();
            response.put("message", "User promoted to ADMIN successfully");
            response.put("user", userService.getUserResponse(promotedUser));

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            Map<String, Object> response = new HashMap<>();
            response.put("error", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }

    // Promote user to MANAGER (Admin only)
    @PostMapping("/promote-to-manager")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> promoteToManager(@RequestBody Map<String, String> request) {
        try {
            String email = request.get("email");
            if (email == null || email.isBlank()) {
                return ResponseEntity.badRequest().body(Map.of("error", "Email is required"));
            }

            User promotedUser = userService.promoteToManager(email);
            Map<String, Object> response = new HashMap<>();
            response.put("message", "User promoted to MANAGER successfully");
            response.put("user", userService.getUserResponse(promotedUser));

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            Map<String, Object> response = new HashMap<>();
            response.put("error", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }

    // Remove role from user (Admin only)
    @PostMapping("/remove-role")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> removeRole(@RequestBody Map<String, String> request) {
        try {
            String email = request.get("email");
            String roleStr = request.get("role");

            if (email == null || email.isBlank()) {
                return ResponseEntity.badRequest().body(Map.of("error", "Email is required"));
            }
            if (roleStr == null || roleStr.isBlank()) {
                return ResponseEntity.badRequest().body(Map.of("error", "Role is required"));
            }

            Role role = Role.valueOf(roleStr.toUpperCase());
            User updatedUser = userService.removeRole(email, role);

            Map<String, Object> response = new HashMap<>();
            response.put("message", "Role removed successfully");
            response.put("user", userService.getUserResponse(updatedUser));

            return ResponseEntity.ok(response);

        } catch (IllegalArgumentException e) {
            Map<String, Object> response = new HashMap<>();
            response.put("error", "Invalid role: " + e.getMessage());
            return ResponseEntity.badRequest().body(response);
        } catch (Exception e) {
            Map<String, Object> response = new HashMap<>();
            response.put("error", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }

}
