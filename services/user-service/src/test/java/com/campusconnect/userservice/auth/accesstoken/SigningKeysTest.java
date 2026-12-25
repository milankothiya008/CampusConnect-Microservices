package com.campusconnect.userservice.auth.accesstoken;

import com.campusconnect.userservice.auth.AuthProperties;
import com.campusconnect.userservice.auth.AuthProperties.AccessTokenSettings;
import com.campusconnect.userservice.auth.AuthProperties.PreviousKey;
import com.campusconnect.userservice.auth.AuthProperties.SigningKey;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Key rotation (F02 D4), without Spring: two key pairs, and tokens signed by each of them. */
class SigningKeysTest {

    private static KeyPair oldKey;
    private static KeyPair newKey;

    private final AccessTokenConfig config = new AccessTokenConfig();

    @BeforeAll
    static void makeKeys() throws Exception {
        oldKey = rsa(2048);
        newKey = rsa(2048);
    }

    @Test
    void duringARotationTokensFromTheOldAndTheNewKeyAreBothAccepted() {
        AuthProperties beforeRotation = properties(signingKey("key-1", oldKey), List.of());
        String oldToken = sign(new SigningKeys(beforeRotation), beforeRotation);

        AuthProperties duringRotation = properties(signingKey("key-2", newKey), List.of(previousKey("key-1", oldKey)));
        SigningKeys keys = new SigningKeys(duringRotation);
        JwtDecoder decoder = config.jwtDecoder(keys, duringRotation);
        String newToken = sign(keys, duringRotation);

        assertThat(decoder.decode(oldToken).getHeaders()).containsEntry("kid", "key-1");
        assertThat(decoder.decode(newToken).getHeaders()).containsEntry("kid", "key-2");
    }

    @Test
    void onceTheOldKeyIsRemovedItsTokensAreRejected() {
        AuthProperties beforeRotation = properties(signingKey("key-1", oldKey), List.of());
        String oldToken = sign(new SigningKeys(beforeRotation), beforeRotation);

        AuthProperties afterRotation = properties(signingKey("key-2", newKey), List.of());
        JwtDecoder decoder = config.jwtDecoder(new SigningKeys(afterRotation), afterRotation);

        assertThatThrownBy(() -> decoder.decode(oldToken)).isInstanceOf(JwtException.class);
    }

    @Test
    void theJwkSetHasEveryPublicKeyAndNoPrivatePart() {
        AuthProperties duringRotation = properties(signingKey("key-2", newKey), List.of(previousKey("key-1", oldKey)));

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> published = (List<Map<String, Object>>) new SigningKeys(duringRotation).publicJwkSetJson().get("keys");

        assertThat(published).extracting(key -> key.get("kid")).containsExactly("key-2", "key-1");
        assertThat(published).allSatisfy(key -> assertThat(key).containsKeys("n", "e").doesNotContainKeys("d", "p", "q"));
    }

    @Test
    void aNewKeyThatKeepsTheOldIdIsRefusedAtStartup() {
        AuthProperties sameId = properties(signingKey("key-1", newKey), List.of(previousKey("key-1", oldKey)));

        assertThatThrownBy(() -> new SigningKeys(sameId)).hasMessageContaining("same id: key-1");
    }

    @Test
    void aWeakKeyIsRefusedAtStartup() throws Exception {
        AuthProperties weak = properties(signingKey("key-1", rsa(1024)), List.of());

        assertThatThrownBy(() -> new SigningKeys(weak)).hasMessageContaining("at least 2048 bits");
    }

    @Test
    void thePrivateKeyNeverAppearsInLogs() {
        SigningKey key = signingKey("key-1", oldKey);

        assertThat(key.toString()).isEqualTo("SigningKey[id=key-1]");
    }

    private String sign(SigningKeys keys, AuthProperties properties) {
        JwtEncoder encoder = config.jwtEncoder(keys);
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(properties.accessToken().issuer())
                .audience(List.of(properties.accessToken().audience()))
                .subject("676b1f")
                .issuedAt(now)
                .expiresAt(now.plusSeconds(900))
                .build();
        JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256).keyId(keys.currentKeyId()).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    private static AuthProperties properties(SigningKey signingKey, List<PreviousKey> previousKeys) {
        AccessTokenSettings accessToken = new AccessTokenSettings(
                "urn:campusconnect:user-service", "campusconnect-api", Duration.ofMinutes(15), signingKey, previousKeys);
        return new AuthProperties(accessToken, null, null); // only the access-token settings matter here
    }

    private static SigningKey signingKey(String id, KeyPair pair) {
        return new SigningKey(id, Base64.getEncoder().encodeToString(pair.getPrivate().getEncoded()));
    }

    private static PreviousKey previousKey(String id, KeyPair pair) {
        return new PreviousKey(id, Base64.getEncoder().encodeToString(pair.getPublic().getEncoded()));
    }

    private static KeyPair rsa(int bits) throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(bits);
        return generator.generateKeyPair();
    }
}
