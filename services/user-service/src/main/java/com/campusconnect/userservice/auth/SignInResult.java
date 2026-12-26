package com.campusconnect.userservice.auth;

import com.campusconnect.userservice.auth.dto.AuthResponse;
import com.campusconnect.userservice.auth.refreshtoken.IssuedRefreshToken;

/**
 * What {@link AuthService} hands to a controller after a login, a refresh or a password change.
 *
 * @param response     the JSON body: access token and user
 * @param refreshToken goes into the {@code cc_refresh} cookie, never into the body
 */
public record SignInResult(AuthResponse response, IssuedRefreshToken refreshToken) {
}
