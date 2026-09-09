package com.app.nurseryServer.Service;

import com.app.nurseryServer.dto.AuthProvider;
import com.app.nurseryServer.dto.Role;
import com.app.nurseryServer.dto.UserRequest;
import com.app.nurseryServer.dto.UserResponse;
import com.app.nurseryServer.model.MyUserDetails;
import com.app.nurseryServer.Repo.UserRepo;
import com.app.nurseryServer.model.User;
import jakarta.transaction.Transactional;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.List;
import java.util.stream.Collectors;

@Service
@Transactional
public class UserService implements UserDetailsService {

    private final UserRepo userRepo;

    private final PasswordEncoder passwordEncoder;

    UserService(PasswordEncoder passwordEncoder, UserRepo userRepo) {
        this.passwordEncoder = passwordEncoder;
        this.userRepo = userRepo;
    }

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        User user = userRepo.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("User not found with email: " + email));
        return new MyUserDetails(user);
    }

    public User createUser(UserRequest userRequest) {
        if (userRepo.existsByEmail(userRequest.email())) {
            throw new RuntimeException("User with email " + userRequest.email() + " already exists.");
        }

        User user = new User();
        user.setName(userRequest.name());
        user.setEmail(userRequest.email());
        String encodedPassword = passwordEncoder.encode(userRequest.password());
        user.setPassword(encodedPassword);
        user.setRoles(Collections.singleton(Role.CUSTOMER));
        user.setAddress(userRequest.address());
        user.setPhoneNumber(userRequest.phoneNumber());
        user.setAuthProvider(AuthProvider.LOCAL);

        return userRepo.save(user);
    }

    public Optional<User> findByEmail(String email) {
        return userRepo.findByEmail(email);
    }

    public User updateUser(User user) {
        return userRepo.save(user);
    }

    public User createOauthUser(User user) {
        user.setPassword(null);
        user.setAuthProvider(AuthProvider.GOOGLE);
        user.setCreatedAt(LocalDateTime.now());
        user.setUpdatedAt(LocalDateTime.now());
        user.setRoles(Collections.singleton(Role.CUSTOMER));
        return userRepo.save(user);
    }

    public UserResponse getUserResponse(User user) {
        return new UserResponse(
                user.getUserId(),
                user.getName(),
                user.getEmail(),
                user.getProfileImageUrl(),
                user.getPhoneNumber(),
                user.getAddress(),
                user.getDob(),
                user.getGender(),
                user.getRoles() == null ? Set.of(Role.CUSTOMER) : user.getRoles(),
                user.getCreatedAt(),
                user.getUpdatedAt()
        );
    }

    public List<UserResponse> getAllUserResponses() {
        return userRepo.findAll().stream()
                .map(this::getUserResponse)
                .collect(Collectors.toList());
    }

    // Promote user to ADMIN role
    public User promoteToAdmin(String email) {
        User user = userRepo.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("User not found with email: " + email));

        Set<Role> roles = new HashSet<>(user.getRoles());
        roles.add(Role.ADMIN);
        user.setRoles(roles);
        user.setUpdatedAt(LocalDateTime.now());

        return userRepo.save(user);
    }

    // Promote user to MANAGER role
    public User promoteToManager(String email) {
        User user = userRepo.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("User not found with email: " + email));

        Set<Role> roles = new HashSet<>(user.getRoles());
        roles.add(Role.MANAGER);
        user.setRoles(roles);
        user.setUpdatedAt(LocalDateTime.now());

        return userRepo.save(user);
    }

    // Remove role from user
    public User removeRole(String email, Role role) {
        User user = userRepo.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("User not found with email: " + email));

        Set<Role> roles = new HashSet<>(user.getRoles());
        roles.remove(role);
        // Ensure user always has at least CUSTOMER role
        if (roles.isEmpty()) {
            roles.add(Role.CUSTOMER);
        }
        user.setRoles(roles);
        user.setUpdatedAt(LocalDateTime.now());

        return userRepo.save(user);
    }

    // Lock account after excessive failed login attempts
    public void lockAccount(String email) {
        User user = userRepo.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
        user.setAccountLocked(true);
        user.setUpdatedAt(LocalDateTime.now());
        userRepo.save(user);
    }

    // Check if account is locked
    public boolean isAccountLocked(String email) {
        return userRepo.findByEmail(email)
                .map(User::getAccountLocked)
                .orElse(false);
    }
}
