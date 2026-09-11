package com.app.nurseryServer.controller;

import com.app.nurseryServer.Service.AuthCookieService;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.List;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final Logger logger =
            LoggerFactory.getLogger(AuthController.class);

    private final AuthenticationManager authenticationManager;
    private final UserService userService;
    private final JwtService jwtService;
    private final FileStorageService fileStorageService;
    private final PasswordEncoder passwordEncoder;
    private final RateLimiter rateLimiter;
    private final AuthCookieService authCookieService;

    public AuthController(
            UserService userService,
            JwtService jwtService,
            AuthenticationManager authenticationManager,
            FileStorageService fileStorageService,
            PasswordEncoder passwordEncoder,
            RateLimiter rateLimiter,
            AuthCookieService authCookieService
    ) {
        this.userService = userService;
        this.jwtService = jwtService;
        this.authenticationManager = authenticationManager;
        this.fileStorageService = fileStorageService;
        this.passwordEncoder = passwordEncoder;
        this.rateLimiter = rateLimiter;
        this.authCookieService = authCookieService;
    }

    // EMAIL / PASSWORD LOGIN

    @PostMapping("/login")
    public ResponseEntity<?> login(
            @Valid @RequestBody LoginRequest loginRequest,
            HttpServletResponse response
    ) {

        String email = loginRequest.email();

        // Check rate limiting
        if (rateLimiter.isRateLimited(email)) {

            logger.warn("Rate limit exceeded for login");
            return ResponseEntity
                    .status(HttpStatus.TOO_MANY_REQUESTS)
                    .body(Map.of(
                            "error", "Too many failed login attempts",
                            "message",
                            "Account temporarily locked. Please try again later."
                    ));
        }

        try {

            UsernamePasswordAuthenticationToken authenticationRequest =
                    new UsernamePasswordAuthenticationToken(
                            email,
                            loginRequest.password()
                    );

            Authentication authentication =
                    authenticationManager.authenticate(
                            authenticationRequest
                    );

            MyUserDetails myUserDetails =
                    (MyUserDetails) authentication.getPrincipal();

            User user = myUserDetails.getUser();

            // Generate JWT
            String jwtToken = jwtService.generateToken(user);

            // Store JWT in HttpOnly cookie
            authCookieService.addAccessToken(
                    response,
                    jwtToken
            );

            // Clear failed attempts
            rateLimiter.clearAttempts(email);

            logger.info(
                    "User {} authenticated successfully",
                    user.getUserId()
            );

            // IMPORTANT:
            // JWT is NOT returned to frontend.
            return ResponseEntity.ok(
                    Map.of(
                            "user",
                            userService.getUserResponse(user),
                            "message",
                            "Login successful"
                    )
            );

        } catch (Exception e) {

            rateLimiter.recordAttempt(email);
            int remainingAttempts =
                    rateLimiter.getRemainingAttempts(email);

            logger.warn(
                    "Authentication failed for user. Remaining attempts: {}",
                    remainingAttempts
            );

            Map<String, Object> errorResponse =
                    new HashMap<>();

            errorResponse.put(
                    "message",
                    "Invalid email or password"
            );

            errorResponse.put(
                    "remaining_attempts",
                    remainingAttempts
            );

            return ResponseEntity
                    .status(HttpStatus.UNAUTHORIZED)
                    .body(errorResponse);
        }
    }

    // REGISTER

    @PostMapping("/register")
    public ResponseEntity<?> register(
            @Valid @RequestBody UserRequest userRequest,
            HttpServletResponse response
    ) {

        String email = userRequest.email();

        try {

            // Rate limit registration
            if (rateLimiter.isRateLimited("register:" + email)) {

                logger.warn(
                        "Register rate limit exceeded for email"
                );

                return ResponseEntity
                        .status(HttpStatus.TOO_MANY_REQUESTS)
                        .body(Map.of(
                                "error",
                                "Too many registration attempts",
                                "message",
                                "Please try again later."
                        ));
            }

            // Check existing user
            if (userService.findByEmail(email).isPresent()) {

                return ResponseEntity
                        .status(HttpStatus.BAD_REQUEST)
                        .body(Map.of(
                                "error",
                                "User already exists",
                                "message",
                                "An account already exists with this email."
                        ));
            }

            // Create user
            User user =
                    userService.createUser(userRequest);

            // Generate JWT
            String jwtToken =
                    jwtService.generateToken(user);

            // Store JWT in HttpOnly cookie
            authCookieService.addAccessToken(
                    response,
                    jwtToken
            );

            // Clear rate limit
            rateLimiter.clearAttempts(
                    "register:" + email
            );

            logger.info(
                    "User registered successfully: {}",
                    user.getUserId()
            );

            // JWT is NOT returned.
            return ResponseEntity
                    .status(HttpStatus.CREATED)
                    .body(Map.of(
                            "user",
                            userService.getUserResponse(user),

                            "message",
                            "Registration successful"
                    ));

        } catch (Exception e) {

            rateLimiter.recordAttempt(
                    "register:" + email
            );

            logger.error(
                    "Registration failed for user",
                    e
            );

            return ResponseEntity
                    .status(HttpStatus.BAD_REQUEST)
                    .body(Map.of(
                            "message",
                            "Registration failed"
                    ));
        }
    }

    // GOOGLE LOGIN
    @GetMapping("/google/login")
    public void redirectToGoogle(
            HttpServletResponse response
    ) throws IOException {

        response.sendRedirect(
                "/oauth2/authorization/google"
        );
    }

    // COMPLETE OAUTH PROFILE

    @PostMapping("/complete-oauth-profile")
    public ResponseEntity<?> completeOAuthProfile(
            @RequestBody OAuthProfileCompletion request,
            Authentication authentication
    ) {

        if (authentication == null ||
                !authentication.isAuthenticated()) {

            logger.warn(
                    "Unauthorized attempt to complete OAuth profile"
            );

            return ResponseEntity
                    .status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of(
                            "error",
                            "User not authenticated"
                    ));
        }

        try {

            MyUserDetails userDetails =
                    (MyUserDetails) authentication.getPrincipal();

            User user =
                    userDetails.getUser();

            user.setPhoneNumber(
                    request.phoneNumber()
            );

            user.setAddress(
                    request.address()
            );

            user.setUpdatedAt(
                    LocalDateTime.now()
            );

            User updatedUser =
                    userService.updateUser(user);

            return ResponseEntity.ok(
                    Map.of(
                            "message",
                            "Profile completed successfully",

                            "user",
                            userService.getUserResponse(
                                    updatedUser
                            )
                    )
            );

        } catch (Exception e) {

            logger.error(
                    "Error completing OAuth profile",
                    e
            );

            return ResponseEntity
                    .status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of(
                            "error",
                            "Failed to complete profile"
                    ));
        }
    }

    // UPDATE USER

    @PutMapping(
            value = "/user/update",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public ResponseEntity<?> updateUser(
            @RequestPart(
                    value = "data",
                    required = false
            )
            UpdateRequest updateRequest,

            @RequestPart(
                    value = "profileImage",
                    required = false
            )
            MultipartFile profileImage,

            Authentication authentication
    ) {

        if (authentication == null ||
                !authentication.isAuthenticated()) {

            return ResponseEntity
                    .status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of(
                            "error",
                            "User not authenticated"
                    ));
        }

        try {

            MyUserDetails userDetails =
                    (MyUserDetails) authentication.getPrincipal();

            User user =
                    userDetails.getUser();

            // Update fields
            if (updateRequest != null) {

                if (updateRequest.name() != null &&
                        !updateRequest.name().isBlank()) {

                    user.setName(
                            updateRequest.name()
                    );
                }

                if (updateRequest.password() != null &&
                        !updateRequest.password().isBlank()) {

                    String encodedPassword =
                            passwordEncoder.encode(
                                    updateRequest.password()
                            );

                    user.setPassword(
                            encodedPassword
                    );
                }

                if (updateRequest.phoneNumber() != null &&
                        !updateRequest.phoneNumber().isBlank()) {

                    user.setPhoneNumber(
                            updateRequest.phoneNumber()
                    );
                }

                if (updateRequest.address() != null &&
                        !updateRequest.address().isBlank()) {

                    user.setAddress(
                            userService.validateAddressJson(updateRequest.address())
                    );
                }

                if (updateRequest.dob() != null) {

                    user.setDob(
                            updateRequest.dob()
                    );
                }

                if (updateRequest.gender() != null &&
                        !updateRequest.gender().isBlank()) {

                    user.setGender(
                            updateRequest.gender()
                    );
                }
            }

            // Profile image
            if (profileImage != null &&
                    !profileImage.isEmpty()) {

                logger.debug(
                        "Uploading profile image for user: {}",
                        user.getUserId()
                );

                fileStorageService.deleteFromSupabase(
                        user.getProfileImageUrl()
                );

                String imageUrl =
                        fileStorageService.storeProfileImage(
                                profileImage,
                                user.getUserId()
                        );

                user.setProfileImageUrl(
                        imageUrl
                );
            }

            user.setUpdatedAt(
                    LocalDateTime.now()
            );

            User updatedUser =
                    userService.updateUser(user);

            UserResponse updatedUserResponse =
                    userService.getUserResponse(
                            updatedUser
                    );

            return ResponseEntity.ok(
                    Map.of(
                            "message",
                            "User updated successfully",

                            "user",
                            updatedUserResponse
                    )
            );

        } catch (Exception e) {

            logger.error(
                    "Error updating user",
                    e
            );

            return ResponseEntity
                    .status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of(
                            "error",
                            "Failed to update user"
                    ));
        }
    }

    // CURRENT USER

    @GetMapping("/me")
    public ResponseEntity<?> getCurrentUser(
            Authentication authentication
    ) {

        if (authentication == null ||
                !authentication.isAuthenticated()) {

            return ResponseEntity
                    .status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of(
                            "authenticated",
                            false
                    ));
        }

        try {

            MyUserDetails userDetails =
                    (MyUserDetails) authentication.getPrincipal();

            User user =
                    userDetails.getUser();

            return ResponseEntity.ok(
                    Map.of(
                            "authenticated",
                            true,

                            "user",
                            userService.getUserResponse(
                                    user
                            )
                    )
            );

        } catch (Exception e) {

            logger.error(
                    "Unable to retrieve current user",
                    e
            );

            return ResponseEntity
                    .status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of(
                            "authenticated",
                            false
                    ));
        }
    }

    // ADMIN USER MANAGEMENT

    @GetMapping("/users")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<UserResponse>> getUsers() {
        return ResponseEntity.ok(userService.getAllUserResponses());
    }

    // PROMOTE USER TO ADMIN

    @PostMapping("/promote-to-admin")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> promoteToAdmin(
            @RequestBody Map<String, String> request
    ) {
        try {
            String email =
                    request.get("email");
            if (email == null ||
                    email.isBlank()) {
                return ResponseEntity.badRequest()
                        .body(Map.of(
                                "error",
                                "Email is required"
                        ));
            }
            User promotedUser =
                    userService.promoteToAdmin(email);

            return ResponseEntity.ok(
                    Map.of(
                            "message",
                            "User promoted to ADMIN successfully",

                            "user",
                            userService.getUserResponse(
                                    promotedUser
                            )
                    )
            );

        } catch (Exception e) {
            logger.error(
                    "Error promoting user to ADMIN",
                    e
            );
            return ResponseEntity
                    .status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of(
                            "error",
                            "Failed to promote user"
                    ));
        }
    }

    // PROMOTE USER TO MANAGER

    @PostMapping("/promote-to-manager")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> promoteToManager(
            @RequestBody Map<String, String> request
    ) {

        try {

            String email =
                    request.get("email");

            if (email == null ||
                    email.isBlank()) {

                return ResponseEntity.badRequest()
                        .body(Map.of(
                                "error",
                                "Email is required"
                        ));
            }

            User promotedUser =
                    userService.promoteToManager(email);

            return ResponseEntity.ok(
                    Map.of(
                            "message",
                            "User promoted to MANAGER successfully",

                            "user",
                            userService.getUserResponse(
                                    promotedUser
                            )
                    )
            );

        } catch (Exception e) {

            logger.error(
                    "Error promoting user to MANAGER",
                    e
            );

            return ResponseEntity
                    .status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of(
                            "error",
                            "Failed to promote user"
                    ));
        }
    }

    // REMOVE ROLE

    @PostMapping("/remove-role")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> removeRole(
            @RequestBody Map<String, String> request
    ) {

        try {

            String email =
                    request.get("email");

            String roleStr =
                    request.get("role");

            if (email == null ||
                    email.isBlank()) {

                return ResponseEntity.badRequest()
                        .body(Map.of(
                                "error",
                                "Email is required"
                        ));
            }

            if (roleStr == null ||
                    roleStr.isBlank()) {

                return ResponseEntity.badRequest()
                        .body(Map.of(
                                "error",
                                "Role is required"
                        ));
            }

            Role role =
                    Role.valueOf(
                            roleStr.toUpperCase()
                    );

            User updatedUser =
                    userService.removeRole(
                            email,
                            role
                    );

            return ResponseEntity.ok(
                    Map.of(
                            "message",
                            "Role removed successfully",

                            "user",
                            userService.getUserResponse(
                                    updatedUser
                            )
                    )
            );

        } catch (IllegalArgumentException e) {

            return ResponseEntity
                    .badRequest()
                    .body(Map.of(
                            "error",
                            "Invalid role"
                    ));

        } catch (Exception e) {

            logger.error(
                    "Error removing user role",
                    e
            );

            return ResponseEntity
                    .status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of(
                            "error",
                            "Failed to remove role"
                    ));
        }
    }
}
