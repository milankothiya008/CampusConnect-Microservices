package com.example.userservice.service;

import com.example.userservice.config.JwtProperties;
import com.example.userservice.dto.request.LoginRequest;
import com.example.userservice.dto.request.LogoutRequest;
import com.example.userservice.dto.request.RefreshTokenRequest;
import com.example.userservice.dto.request.RegisterRequest;
import com.example.userservice.dto.response.AuthResponse;
import com.example.userservice.dto.response.RotatedRefreshToken;
import com.example.userservice.dto.response.UserResponse;
import com.example.userservice.entity.User;
import com.example.userservice.enums.GlobalRole;
import lombok.extern.slf4j.Slf4j;
import com.example.userservice.exception.EmailAlreadyExistsException;
import com.example.userservice.mapper.UserMapper;
import com.example.userservice.repository.UserRepository;
import com.example.userservice.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;
    private final UserMapper userMapper;
    private final JwtProperties jwtProperties;

    @Transactional
    public UserResponse register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase();
        if (userRepository.existsByEmailAndDeletedFalse(email)) {
            throw new EmailAlreadyExistsException("Email is already registered");
        }
        User user = userMapper.toEntity(request);

        user.setName(request.name().trim());
        user.setEmail(email);

        user.setPasswordHash(passwordEncoder.encode(request.password()));

        user.setGlobalRole(GlobalRole.USER);
        user.setEmailVerified(false);
        user.setActive(true);
        user.setDeleted(false);

        User savedUser = userRepository.save(user);

        return userMapper.toResponse(savedUser);
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {

        String email = request.email().trim().toLowerCase();


        Authentication authentication = authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(email, request.password()));


        User user = userRepository.findByEmailAndDeletedFalse(email).orElseThrow(() -> new IllegalArgumentException("Invalid email or password"));


        String accessToken = jwtService.generateAccessToken(user);


        String refreshToken = refreshTokenService.createRefreshToken(user);


        return new AuthResponse(accessToken, refreshToken, "Bearer", getAccessTokenExpiration(), userMapper.toResponse(user));
    }

    public AuthResponse refresh(RefreshTokenRequest request) {

        RotatedRefreshToken rotatedToken = refreshTokenService.rotateRefreshToken(request.refreshToken());

        User user = rotatedToken.user();

        String accessToken = jwtService.generateAccessToken(user);

        return new AuthResponse(accessToken, rotatedToken.rawRefreshToken(), "Bearer", getAccessTokenExpiration(), userMapper.toResponse(user));
    }

    public void logout(LogoutRequest request) {

        refreshTokenService.revokeRefreshToken(request.refreshToken());
    }

    public long getAccessTokenExpiration() {
        return jwtProperties.accessTokenExpiration();
    }
}