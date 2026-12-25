package com.campusconnect.userservice.auth;

import com.campusconnect.userservice.auth.dto.AuthResponse;
import com.campusconnect.userservice.auth.dto.LoginRequest;
import com.campusconnect.userservice.auth.dto.LogoutRequest;
import com.campusconnect.userservice.auth.dto.RefreshTokenRequest;
import com.campusconnect.userservice.auth.jwt.JwtProperties;
import com.campusconnect.userservice.auth.jwt.JwtService;
import com.campusconnect.userservice.auth.refreshtoken.RefreshTokenService;
import com.campusconnect.userservice.auth.refreshtoken.RotatedRefreshToken;
import com.campusconnect.userservice.common.error.BusinessException;
import com.campusconnect.userservice.common.error.ErrorCode;
import com.campusconnect.userservice.user.User;
import com.campusconnect.userservice.user.UserMapper;
import com.campusconnect.userservice.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;
    private final UserMapper userMapper;
    private final JwtProperties jwtProperties;

    public AuthResponse login(LoginRequest request) {
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.email(), request.password()));
        User user = userRepository.findByEmailAndDeletedFalse(request.email())
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_CREDENTIALS));
        String accessToken = jwtService.generateAccessToken(user);
        String refreshToken = refreshTokenService.createRefreshToken(user);
        return buildAuthResponse(accessToken, refreshToken, user);
    }

    public AuthResponse refresh(RefreshTokenRequest request) {
        RotatedRefreshToken rotatedToken = refreshTokenService.rotateRefreshToken(request.refreshToken());
        User user = rotatedToken.user();
        return buildAuthResponse(jwtService.generateAccessToken(user), rotatedToken.rawRefreshToken(), user);
    }

    public void logout(LogoutRequest request) {
        refreshTokenService.revokeRefreshToken(request.refreshToken());
    }

    private AuthResponse buildAuthResponse(String accessToken, String refreshToken, User user) {
        return new AuthResponse(accessToken, refreshToken, "Bearer",
                jwtProperties.accessTokenExpiration(), userMapper.toResponse(user));
    }
}
