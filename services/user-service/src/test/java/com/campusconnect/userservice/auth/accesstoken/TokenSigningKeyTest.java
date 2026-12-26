package com.campusconnect.userservice.auth.accesstoken;

import com.campusconnect.userservice.auth.AuthProperties;
import com.campusconnect.userservice.auth.AuthProperties.AccessTokenSettings;
import com.campusconnect.userservice.auth.AuthProperties.SigningKey;
import org.junit.jupiter.api.Test;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPublicKey;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Plain unit tests of the key handling: no Spring, no database. Signing and checking are tested in AuthFlowTest. */
class TokenSigningKeyTest {

    @Test
    void thePublicKeyIsCalculatedFromThePrivateKey() throws Exception {
        KeyPair pair = rsa(2048);

        TokenSigningKey key = new TokenSigningKey(properties(base64(pair)));

        assertThat(key.getId()).isEqualTo("key-1");
        assertThat(key.getPublicKey().getModulus()).isEqualTo(((RSAPublicKey) pair.getPublic()).getModulus());
    }

    @Test
    void pemAndPlainBase64AreBothAccepted() throws Exception {
        KeyPair pair = rsa(2048);
        String pem = "-----BEGIN PRIVATE KEY-----\n"
                + Base64.getMimeEncoder().encodeToString(pair.getPrivate().getEncoded())
                + "\n-----END PRIVATE KEY-----\n";

        TokenSigningKey key = new TokenSigningKey(properties(pem));

        assertThat(key.getPublicKey().getModulus()).isEqualTo(((RSAPublicKey) pair.getPublic()).getModulus());
    }

    @Test
    @SuppressWarnings("unchecked")
    void thePublishedKeySetHasThePublicHalfOnly() throws Exception {
        TokenSigningKey key = new TokenSigningKey(properties(base64(rsa(2048))));

        List<Map<String, Object>> published = (List<Map<String, Object>>) key.publicJwkSetJson().get("keys");

        assertThat(published).hasSize(1);
        assertThat(published.get(0))
                .containsEntry("kid", "key-1").containsEntry("alg", "RS256").containsEntry("use", "sig")
                .containsKeys("n", "e")                                      // the public key
                .doesNotContainKeys("d", "p", "q", "dp", "dq", "qi");        // the private parts
    }

    @Test
    void aWeakOrBrokenKeyStopsTheServiceFromStarting() throws Exception {
        assertThatThrownBy(() -> new TokenSigningKey(properties(base64(rsa(1024)))))
                .hasMessageContaining("at least 2048 bits");
        assertThatThrownBy(() -> new TokenSigningKey(properties("bm90IGEga2V5")))
                .hasMessageContaining("not an RSA key in PKCS#8 format")
                .hasMessageNotContaining("bm90IGEga2V5"); // the key text never reaches a log
    }

    @Test
    void thePrivateKeyNeverAppearsInLogs() {
        assertThat(new SigningKey("key-1", "secret-key-text").toString()).isEqualTo("SigningKey[id=key-1]");
    }

    private static AuthProperties properties(String privateKey) {
        AccessTokenSettings accessToken = new AccessTokenSettings("urn:campusconnect:user-service",
                "campusconnect-api", Duration.ofMinutes(15), new SigningKey("key-1", privateKey));
        return new AuthProperties(accessToken, null, null); // only the access-token settings matter here
    }

    private static String base64(KeyPair pair) {
        return Base64.getEncoder().encodeToString(pair.getPrivate().getEncoded());
    }

    private static KeyPair rsa(int bits) throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(bits);
        return generator.generateKeyPair();
    }
}
