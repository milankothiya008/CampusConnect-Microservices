package com.campusconnect.userservice.auth.accesstoken;

import com.campusconnect.userservice.auth.AuthProperties;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;
import org.springframework.stereotype.Component;

import java.security.interfaces.RSAPrivateCrtKey;
import java.security.interfaces.RSAPublicKey;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

/**
 * The RSA keys behind access tokens, as a JWK set: the standard JSON format for keys, RFC 7517 (F02 D3, D4).
 *
 * <ul>
 *   <li>The <b>current</b> key pair signs new tokens. Its private half never leaves this class.</li>
 *   <li><b>Previous</b> public keys keep tokens signed before a key rotation valid until they expire.</li>
 * </ul>
 */
@Component
class SigningKeys {

    private final RSAKey currentKey;   // public and private half
    private final JWKSet publicKeys;   // current and previous keys, public halves only

    SigningKeys(AuthProperties properties) {
        AuthProperties.AccessTokenSettings settings = properties.accessToken();

        RSAPrivateCrtKey privateKey = RsaKeys.privateKey(settings.signingKey().privateKey());
        this.currentKey = jwk(settings.signingKey().id(), RsaKeys.publicKeyOf(privateKey))
                .privateKey(privateKey)
                .build();

        List<JWK> keys = new ArrayList<>();
        keys.add(currentKey.toPublicJWK());
        for (AuthProperties.PreviousKey previous : settings.previousKeys()) {
            keys.add(jwk(previous.id(), RsaKeys.publicKey(previous.publicKey())).build());
        }
        requireUniqueIds(keys);
        this.publicKeys = new JWKSet(keys);
    }

    String currentKeyId() {
        return currentKey.getKeyID();
    }

    /** For signing: the current key only. */
    JWKSource<SecurityContext> signingKeySource() {
        return new ImmutableJWKSet<>(new JWKSet(currentKey));
    }

    /** For checking: every public key; the token's {@code kid} header picks the right one. */
    JWKSource<SecurityContext> verificationKeySource() {
        return new ImmutableJWKSet<>(publicKeys);
    }

    /** The JWK set document published at {@code /.well-known/jwks.json}. */
    Map<String, Object> publicJwkSetJson() {
        return publicKeys.toJSONObject();
    }

    private static RSAKey.Builder jwk(String id, RSAPublicKey publicKey) {
        return new RSAKey.Builder(publicKey)
                .keyID(id)
                .keyUse(KeyUse.SIGNATURE)
                .algorithm(JWSAlgorithm.RS256);
    }

    /** Two keys with the same id would make "which key signed this?" ambiguous. */
    private static void requireUniqueIds(List<JWK> keys) {
        var ids = new HashSet<String>();
        for (JWK key : keys) {
            if (!ids.add(key.getKeyID())) {
                throw new IllegalStateException("Two JWT keys have the same id: " + key.getKeyID());
            }
        }
    }
}
