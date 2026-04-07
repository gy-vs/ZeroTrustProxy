package com.zerotrust.auth.service;

import com.zerotrust.auth.dto.*;
import com.zerotrust.auth.entity.User;
import com.zerotrust.auth.repository.UserRepository;
import io.jsonwebtoken.Claims;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final AuditLogService auditLogService;

    public User register(RegisterRequest request) {
        if (userRepository.existsByUsername(request.getUsername())) {
            throw new RuntimeException("Username already exists");
        }

        User user = new User();
        user.setUsername(request.getUsername());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setEmail(request.getEmail());
        user.setPhone(request.getPhone());
        user.setEnabled(true);
        user.setGroups(new HashSet<>());

        return userRepository.save(user);
    }

    public LoginResponse login(LoginRequest request) {
        User user = userRepository.findByUsername(request.getUsername())
                .orElseThrow(() -> {
                    auditLogService.logLoginFailure(request.getUsername(), "User not found");
                    return new RuntimeException("Invalid credentials");
                });

        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            auditLogService.logLoginFailure(request.getUsername(), "Invalid password");
            throw new RuntimeException("Invalid credentials");
        }

        if (!user.isEnabled()) {
            auditLogService.logLoginFailure(request.getUsername(), "User disabled");
            throw new RuntimeException("User is disabled");
        }

        boolean mfaDone = !user.isMfaEnabled();
        String accessToken = tokenService.generateAccessToken(user, mfaDone);
        String refreshToken = tokenService.generateRefreshToken(user);

        auditLogService.logLoginSuccess(user.getId(), user.getUsername());

        return LoginResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .mfaRequired(user.isMfaEnabled())
                .user(toUserResponse(user))
                .build();
    }

    public Optional<User> findByUsername(String username) {
        return userRepository.findByUsername(username);
    }

    public Optional<User> findById(Long id) {
        return userRepository.findById(id);
    }

    public boolean validatePassword(User user, String password) {
        return passwordEncoder.matches(password, user.getPassword());
    }

    public User updateEmail(Long id, String email) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("User not found"));
        user.setEmail(email);
        return userRepository.save(user);
    }

    public void disableUser(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("User not found"));
        user.setEnabled(false);
        userRepository.save(user);
    }

    public UserResponse getUser(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("User not found"));
        return toUserResponse(user);
    }

    public UserResponse updateUser(Long id, UpdateUserRequest request) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("User not found"));

        if (request.getEmail() != null) user.setEmail(request.getEmail());
        if (request.getPhone() != null) user.setPhone(request.getPhone());

        user = userRepository.save(user);
        return toUserResponse(user);
    }

    public void updateStatus(Long id, boolean enabled) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("User not found"));
        user.setEnabled(enabled);
        userRepository.save(user);
    }

    public Map<String, Object> getUserInfoFromToken(String token) {
        Claims claims = tokenService.parseToken(token);
        if (claims == null) {
            throw new RuntimeException("Invalid token");
        }

        Map<String, Object> userInfo = new HashMap<>();
        userInfo.put("sub", claims.getSubject());
        userInfo.put("preferred_username", claims.get("preferred_username"));
        userInfo.put("email", claims.get("email"));
        userInfo.put("groups", claims.get("groups"));
        userInfo.put("mfa_done", claims.get("mfa_done"));

        return userInfo;
    }

    private UserResponse toUserResponse(User user) {
        return UserResponse.builder()
                .id(user.getId())
                .username(user.getUsername())
                .email(user.getEmail())
                .phone(user.getPhone())
                .enabled(user.isEnabled())
                .mfaEnabled(user.isMfaEnabled())
                .groups(user.getGroups().stream()
                        .map(g -> g.getName())
                        .collect(Collectors.toList()))
                .build();
    }
}
