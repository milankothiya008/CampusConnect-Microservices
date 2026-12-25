package com.campusconnect.userservice.auth.accesstoken;

import java.math.BigInteger;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.interfaces.RSAPrivateCrtKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.RSAPublicKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

/**
 * Reads RSA keys from configuration text: PEM, or the same base64 without the BEGIN/END lines
 * (a single line fits in an environment variable).
 *
 * <p>Error messages never contain the key itself.
 */
final class RsaKeys {

    /** Below 2048 bits, RSA is considered breakable. */
    private static final int MIN_KEY_BITS = 2048;

    private static final String HOW_TO_GENERATE =
            "Generate one with: openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 "
                    + "| openssl pkcs8 -topk8 -nocrypt -outform DER | base64 -w0";

    private RsaKeys() {
    }

    static RSAPrivateCrtKey privateKey(String text) {
        RSAPrivateCrtKey key;
        try {
            key = (RSAPrivateCrtKey) rsa().generatePrivate(new PKCS8EncodedKeySpec(decode(text)));
        } catch (GeneralSecurityException | IllegalArgumentException | ClassCastException e) {
            throw new IllegalStateException("The JWT private key is not an RSA key in PKCS#8 format. " + HOW_TO_GENERATE, e);
        }
        requireStrong(key.getModulus());
        return key;
    }

    static RSAPublicKey publicKey(String text) {
        RSAPublicKey key;
        try {
            key = (RSAPublicKey) rsa().generatePublic(new X509EncodedKeySpec(decode(text)));
        } catch (GeneralSecurityException | IllegalArgumentException | ClassCastException e) {
            throw new IllegalStateException("A previous JWT public key is not an RSA public key in X.509 format", e);
        }
        requireStrong(key.getModulus());
        return key;
    }

    /** The public half, computed from the private key, so only one secret has to be configured. */
    static RSAPublicKey publicKeyOf(RSAPrivateCrtKey privateKey) {
        try {
            return (RSAPublicKey) rsa().generatePublic(
                    new RSAPublicKeySpec(privateKey.getModulus(), privateKey.getPublicExponent()));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Could not compute the public key", e);
        }
    }

    private static byte[] decode(String text) {
        String base64 = text.replaceAll("-----(BEGIN|END) [A-Z ]+-----", "").replaceAll("\\s", "");
        return Base64.getDecoder().decode(base64);
    }

    private static void requireStrong(BigInteger modulus) {
        if (modulus.bitLength() < MIN_KEY_BITS) {
            throw new IllegalStateException("JWT keys must be at least " + MIN_KEY_BITS + " bits. " + HOW_TO_GENERATE);
        }
    }

    private static KeyFactory rsa() throws GeneralSecurityException {
        return KeyFactory.getInstance("RSA");
    }
}
