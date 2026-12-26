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

@Getter
@Component
class TokenSigningKey {

    private static final int MIN_KEY_BITS = 2048;
    private static final String HOW_TO_GENERATE =
            "Generate one with: openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 "
                    + "| openssl pkcs8 -topk8 -nocrypt -outform DER | base64 -w0";

    private final String id;
    private final RSAPublicKey publicKey;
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

    Map<String, Object> publicJwkSetJson() {
        return new JWKSet(jwk).toJSONObject();
    }

    private static RSAPrivateCrtKey readPrivateKey(String text) {
        RSAPrivateCrtKey key;
        try {
            String base64 = text.replaceAll("-----(BEGIN|END) [A-Z ]+-----", "").replaceAll("\\s", "");
            byte[] bytes = Base64.getDecoder().decode(base64);
            key = (RSAPrivateCrtKey) KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(bytes));
        } catch (GeneralSecurityException | IllegalArgumentException | ClassCastException e) {
            throw new IllegalStateException("The JWT private key is not an RSA key in PKCS#8 format. " + HOW_TO_GENERATE, e);
        }
        if (key.getModulus().bitLength() < MIN_KEY_BITS) {
            throw new IllegalStateException("The JWT key must be at least " + MIN_KEY_BITS + " bits. " + HOW_TO_GENERATE);
        }
        return key;
    }

    private static RSAPublicKey publicKeyOf(RSAPrivateCrtKey privateKey) {
        try {
            RSAPublicKeySpec spec = new RSAPublicKeySpec(privateKey.getModulus(), privateKey.getPublicExponent());
            return (RSAPublicKey) KeyFactory.getInstance("RSA").generatePublic(spec);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Could not calculate the public key", e);
        }
    }
}
