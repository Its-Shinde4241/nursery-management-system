package com.app.nurseryServer.model;

import com.app.nurseryServer.dto.AuthProvider;
import com.app.nurseryServer.dto.Role;
import jakarta.persistence.*;
import jakarta.validation.constraints.Pattern;
import lombok.*;

import java.nio.ByteBuffer;
import java.time.LocalDateTime;
import java.util.*;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Entity(name = "users")
public class User {
    @Id
    @GeneratedValue
    private UUID id;

    // surrogate key for business logic
    @Column(nullable = false, unique = true, updatable = false)
    private String userId;

    @Column(nullable = false)
    private String name;

    private String password;

    @Column(unique = true, nullable = false)
    @Pattern(regexp = "^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}$", message = "Invalid email format")
    private String email;


    @Column(columnDefinition = "TEXT")
    private String address;

    @Column(length = 20, unique = true)
    private String phoneNumber;

    private Date dob;
    private String gender;

    @Column(length = 1000)
    private String profileImageUrl;

    @Column(unique = true)
    private String googleId;

    @Column(name = "auth_provider", nullable = false)
    private AuthProvider authProvider = AuthProvider.LOCAL;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @Column(nullable = false)
    private Boolean accountLocked = false;

    @Setter
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "user_roles", joinColumns = @JoinColumn(name = "user_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false)
    private Set<Role> roles = new HashSet<>();

    @PrePersist
    public void generateUserId() {

        if (this.userId == null) {
            UUID uuid = UUID.randomUUID();
            ByteBuffer bb = ByteBuffer.wrap(new byte[16]);
            bb.putLong(uuid.getMostSignificantBits());
            bb.putLong(uuid.getLeastSignificantBits());

            this.userId = Base64.getUrlEncoder().withoutPadding().encodeToString(bb.array());
        }

        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    public void preUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
    // private String role;
}
