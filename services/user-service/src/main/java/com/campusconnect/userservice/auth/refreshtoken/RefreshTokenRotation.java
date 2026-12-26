package com.campusconnect.userservice.auth.refreshtoken;

/**
 * The result of a refresh, as {@link RefreshTokenService#rotate} returns it.
 *
 * @param userId    whose session it is
 * @param nextToken the token that replaces the old one
 */
public record RefreshTokenRotation(String userId, IssuedRefreshToken nextToken) {
}
