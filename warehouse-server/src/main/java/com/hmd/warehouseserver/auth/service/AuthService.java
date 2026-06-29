package com.hmd.warehouseserver.auth.service;

import com.hmd.warehouseserver.auth.dto.AuthResponse;
import com.hmd.warehouseserver.auth.dto.LoginRequest;
import com.hmd.warehouseserver.auth.dto.RefreshTokenRequest;
import com.hmd.warehouseserver.auth.dto.RegisterRequest;
import com.hmd.warehouseserver.auth.dto.UserResponse;
import com.hmd.warehouseserver.auth.entity.Role;
import com.hmd.warehouseserver.auth.entity.User;
import com.hmd.warehouseserver.auth.entity.UserStatus;
import com.hmd.warehouseserver.auth.repository.RoleRepository;
import com.hmd.warehouseserver.auth.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    private static final String DEFAULT_ROLE = "OPERATOR";

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (userRepository.existsByUsername(request.getUsername())) {
            throw new IllegalArgumentException("Username is already taken: " + request.getUsername());
        }

        Role defaultRole = roleRepository.findByCode(DEFAULT_ROLE)
                .orElseThrow(() -> new IllegalStateException("Default role not found: " + DEFAULT_ROLE));

        User user = User.builder()
                .username(request.getUsername())
                .password(passwordEncoder.encode(request.getPassword()))
                .fullName(request.getFullName())
                .status(UserStatus.ACTIVE)
                .roles(Set.of(defaultRole))
                .build();

        user = userRepository.save(user);
        return buildAuthResponse(user);
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByUsername(request.getUsername())
                .orElseThrow(() -> new IllegalArgumentException("Invalid username or password."));

        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new IllegalArgumentException("Invalid username or password.");
        }

        if (user.getStatus() == UserStatus.INACTIVE) {
            throw new IllegalStateException("Account is inactive.");
        }

        user.setLastLoginAt(Instant.now());
        user = userRepository.save(user);

        return buildAuthResponse(user);
    }

    @Transactional(readOnly = true)
    public AuthResponse refresh(RefreshTokenRequest request) {
        if (!jwtService.isTokenValid(request.getRefreshToken())) {
            throw new IllegalArgumentException("Refresh token is invalid or expired.");
        }

        String username = jwtService.extractUsername(request.getRefreshToken());
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("Refresh token user was not found."));

        if (user.getStatus() == UserStatus.INACTIVE) {
            throw new IllegalStateException("Account is inactive.");
        }

        return buildAuthResponse(user);
    }

    private UserResponse toUserResponse(User user) {
        Set<String> roleCodes = user.getRoles().stream()
                .map(Role::getCode)
                .collect(Collectors.toSet());

        return UserResponse.builder()
                .id(user.getId())
                .username(user.getUsername())
                .fullName(user.getFullName())
                .status(user.getStatus().name())
                .roles(roleCodes)
                .createdAt(user.getCreatedAt())
                .build();
    }

    private AuthResponse buildAuthResponse(User user) {
        String accessToken = jwtService.generateAccessToken(user);
        String refreshToken = jwtService.generateRefreshToken(user);

        return AuthResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .expiresIn(jwtService.getAccessTokenExpirationMs())
                .user(toUserResponse(user))
                .build();
    }
}
