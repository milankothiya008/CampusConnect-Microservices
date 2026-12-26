package com.campusconnect.userservice.auth.accesstoken;

import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.Map;

/**
 * Publishes our public keys at the standard address, so any service can check our tokens without
 * sharing a secret with us (F02 D3).
 *
 * <p>The one endpoint without our {@code ApiResponse} envelope: its format is fixed by RFC 7517,
 * and JWT libraries read it as it is.
 */
@RestController
@RequiredArgsConstructor
class JwksController {

    private final TokenSigningKey key;

    /** Checkers keep the keys for 5 minutes instead of asking on every request. */
    @GetMapping(value = "/.well-known/jwks.json", produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<Map<String, Object>> publicKeys() {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(Duration.ofMinutes(5)).cachePublic())
                .body(key.publicJwkSetJson());
    }
}
