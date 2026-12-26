package com.campusconnect.userservice.auth.accesstoken;

import com.campusconnect.userservice.auth.AuthProperties;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import lombok.Getter;
import org.springframework.stereotype.Component;

import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.interfaces.RSAPrivateCrtKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.RSAPublicKeySpec;
import java.util.Base64;
import java.util.Map;

/**
 * The RSA key pair behind access tokens (F02 D3), read once at startup from JWT_KEY_ID and JWT_PRIVATE_KEY.
 *
 * <ul>
 *   <li>The <b>private</b> half signs tokens. It never leaves this service.</li>
 *   <li>The <b>public</b> half checks tokens, here and in every other service (published as JWKS).</li>
 * </ul>
 * Only the private key is configured: the public key is calculated from it.
 */
@Getter
@Component
class TokenSigningKey {

    /** Below 2048 bits, RSA is considered breakable. */
    private static final int MIN_KEY_BITS = 2048;
    private static final String HOW_TO_GENERATE =
            "Generate one with: openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 "
                    + "| openssl pkcs8 -topk8 -nocrypt -outform DER | base64 -w0";

    /** The {@code kid} written in every token's header: tells a checker which key signed it. */
    private final String id;
    private final RSAPublicKey publicKey;
    /** The same key as a JWK (the JSON key format of RFC 7517), private half included: what the signer needs. */
    private final RSAKey jwk;

    TokenSigningKey(AuthProperties properties) {
        AuthProperties.SigningKey settings = properties.accessToken().signingKey();
        RSAPrivateCrtKey privateKey = readPrivateKey(settings.privateKey());

        this.id = settings.id();
        this.publicKey = publicKeyOf(privateKey);
        this.jwk = new RSAKey.Builder(publicKey)
                .privateKey(privateKey)
                .keyID(id)
                .keyUse(KeyUse.SIGNATURE)
                .algorithm(JWSAlgorithm.RS256)
                .build();
    }

    /** The document at {@code /.well-known/jwks.json}: {@code {"keys": [...]}}, public half only. */
    Map<String, Object> publicJwkSetJson() {
        return new JWKSet(jwk).toJSONObject(); // toJSONObject() leaves every private part out
    }

    /** PEM, or the same base64 without the BEGIN/END lines (one line fits in an environment variable). */
    private static RSAPrivateCrtKey readPrivateKey(String text) {
        RSAPrivateCrtKey key;
        try {
            String base64 = text.replaceAll("-----(BEGIN|END) [A-Z ]+-----", "").replaceAll("\\s", "");
            byte[] bytes = Base64.getDecoder().decode(base64);
            key = (RSAPrivateCrtKey) KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(bytes));
        } catch (GeneralSecurityException | IllegalArgumentException | ClassCastException e) {
            // The message never contains the key itself.
            throw new IllegalStateException("The JWT private key is not an RSA key in PKCS#8 format. " + HOW_TO_GENERATE, e);
        }
        if (key.getModulus().bitLength() < MIN_KEY_BITS) {
            throw new IllegalStateException("The JWT key must be at least " + MIN_KEY_BITS + " bits. " + HOW_TO_GENERATE);
        }
        return key;
    }

    /** An RSA public key is two numbers (modulus, public exponent), and the private key contains both. */
    private static RSAPublicKey publicKeyOf(RSAPrivateCrtKey privateKey) {
        try {
            RSAPublicKeySpec spec = new RSAPublicKeySpec(privateKey.getModulus(), privateKey.getPublicExponent());
            return (RSAPublicKey) KeyFactory.getInstance("RSA").generatePublic(spec);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Could not calculate the public key", e);
        }
    }
}
