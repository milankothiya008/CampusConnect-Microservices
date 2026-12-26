package com.campusconnect.userservice.auth.accesstoken;

import java.time.Duration;

/**
 * A signed access token, as {@link AccessTokenIssuer} returns it.
 *
 * @param value    the JWT text: header.payload.signature
 * @param validFor how long it works (15 minutes); the client receives it as {@code expiresIn}
 */
public record AccessToken(String value, Duration validFor) {
}
