package com.campusconnect.userservice.auth;

import com.campusconnect.userservice.common.web.CookieSettings;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;
import java.util.List;

/** Settings from {@code app.auth.*}. The service refuses to start if one is missing (fail fast). */
@Validated
@ConfigurationProperties("app.auth")
public record AuthProperties(
        @NotNull @Valid AccessTokenSettings accessToken,
        @NotNull @Valid RefreshTokenSettings refreshToken,
        @NotNull @Valid LoginAttemptSettings loginAttempts
) {

    /**
     * @param issuer       the {@code iss} claim: who made the token; every service checks it
     * @param audience     the {@code aud} claim: who the token is for; every service checks it
     * @param ttl          lifetime of an access token. Short, because a JWT can't be revoked (F02 D5)
     * @param signingKey   the key pair user-service signs with
     * @param previousKeys public keys of earlier signing keys, still accepted during a key rotation (F02 D4)
     */
    public record AccessTokenSettings(
            @NotBlank String issuer,
            @NotBlank String audience,
            @NotNull Duration ttl,
            @NotNull @Valid SigningKey signingKey,
            List<@Valid PreviousKey> previousKeys
    ) {
        public AccessTokenSettings {
            previousKeys = previousKeys == null ? List.of() : List.copyOf(previousKeys);
        }
    }

    /**
     * @param id         the {@code kid} header of every token it signs, so a checker knows which key to use
     * @param privateKey RSA private key, PKCS#8, as PEM or plain base64; from the JWT_PRIVATE_KEY variable
     */
    public record SigningKey(@NotBlank String id, @NotBlank String privateKey) {

        /** A record prints every field by default; never let the private key reach a log. */
        @Override
        public String toString() {
            return "SigningKey[id=" + id + "]";
        }
    }

    /** @param publicKey RSA public key (X.509 SubjectPublicKeyInfo), as PEM or plain base64 */
    public record PreviousKey(@NotBlank String id, @NotBlank String publicKey) {
    }

    /**
     * @param ttl                idle timeout: a session that isn't refreshed for this long ends
     * @param sessionMaxLifetime absolute timeout: every session ends this long after login, however often it is used
     * @param reuseGracePeriod   an already-used token that comes back within this time counts as a second tab
     *                           refreshing at the same moment, not as theft (F02 D7)
     * @param cookie             how the {@code cc_refresh} cookie is sent
     */
    public record RefreshTokenSettings(
            @NotNull Duration ttl,
            @NotNull Duration sessionMaxLifetime,
            @NotNull Duration reuseGracePeriod,
            @NotNull @Valid CookieSettings cookie
    ) {
    }

    /** @param maxAttempts sign-in attempts per email address per {@code window}, wrong or right */
    public record LoginAttemptSettings(@Min(1) int maxAttempts, @NotNull Duration window) {
    }
}
