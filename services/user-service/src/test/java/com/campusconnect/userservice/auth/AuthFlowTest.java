package com.campusconnect.userservice.auth;

import com.campusconnect.userservice.auth.refreshtoken.RefreshToken;
import com.campusconnect.userservice.support.AccountTestSupport;
import com.campusconnect.userservice.common.text.Hashing;
import com.campusconnect.userservice.user.User;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.index.IndexInfo;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpHeaders;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.lessThanOrEqualTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** F02 as a client uses it: sign in, use the API, renew the session, sign out. */
class AuthFlowTest extends AccountTestSupport {

    private static final int SEVEN_DAYS = (int) Duration.ofDays(7).toSeconds();

    @Autowired
    JwtDecoder jwtDecoder;

    @Autowired
    JwtEncoder ourEncoder;

    @Test
    void loginReturnsAnAccessTokenAndSetsTheRefreshCookie() throws Exception {
        createStudent();

        login(EMAIL, PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Signed in."))
                .andExpect(jsonPath("$.data.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.data.expiresInSeconds").value(900))
                .andExpect(jsonPath("$.data.user.email").value(EMAIL))
                .andExpect(jsonPath("$.data.refreshToken").doesNotExist()) // only in the cookie
                .andExpect(cookie().httpOnly(RefreshCookie.NAME, true))
                .andExpect(cookie().path(RefreshCookie.NAME, "/api/v1/auth"))
                .andExpect(cookie().sameSite(RefreshCookie.NAME, "Lax"))
                .andExpect(cookie().maxAge(RefreshCookie.NAME, allOf(greaterThan(SEVEN_DAYS - 10), lessThanOrEqualTo(SEVEN_DAYS))));
    }

    @Test
    void theAccessTokenCarriesOnlyStandardClaimsAndTheRole() throws Exception {
        User student = createStudent();

        Jwt token = jwtDecoder.decode(signIn().accessToken());

        assertThat(token.getHeaders()).containsEntry("alg", "RS256").containsEntry("kid", "test-key").containsEntry("typ", "JWT");
        // A URN, not a URL: read it as a string (Jwt.getIssuer() expects a URL and would throw).
        assertThat(token.getClaimAsString("iss")).isEqualTo("urn:campusconnect:user-service");
        assertThat(token.getAudience()).containsExactly("campusconnect-api");
        assertThat(token.getSubject()).isEqualTo(student.getId());
        assertThat(token.getClaimAsString("role")).isEqualTo("STUDENT");
        assertThat(token.getClaimAsString("department")).isEqualTo("CE");
        assertThat(token.getClaimAsString("batch")).isEqualTo("24");
        assertThat(token.getClaimAsString("sid")) // the session: what sign-out ends
                .isEqualTo(mongo.getCollection("refresh_tokens").find().first().getString("session_id"));
        assertThat(token.getId()).isNull(); // no jti: nothing needs one
        assertThat(Duration.between(token.getIssuedAt(), token.getExpiresAt())).isEqualTo(Duration.ofMinutes(15));
        assertThat(token.getClaims()).doesNotContainKeys("email", "name"); // anyone holding a JWT can read it
    }

    @Test
    void aWrongPasswordAndAnUnknownEmailGetTheSameAnswer() throws Exception {
        createStudent();

        for (var attempt : List.of(List.of(EMAIL, "wrong-password"), List.of("24ceuog999@ddu.ac.in", PASSWORD))) {
            login(attempt.get(0), attempt.get(1))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.errorCode").value("INVALID_CREDENTIALS"));
        }
    }

    @Test
    void onlyTheRightPasswordRevealsThatAnAccountIsDeactivated() throws Exception {
        User student = createStudent();
        String accessToken = signIn().accessToken();
        setActive(student, false); // directly in the database: the session is still open

        login(EMAIL, "wrong-password").andExpect(jsonPath("$.errorCode").value("INVALID_CREDENTIALS"));
        login(EMAIL, PASSWORD)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("ACCOUNT_DISABLED"));
        // Even with a session still open, user-service refuses a deactivated account at once.
        profile(accessToken)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("ACCOUNT_DISABLED"));
    }

    @Test
    void aPasswordHashFromBeforeF01IsUpgradedAtSignIn() throws Exception {
        User student = createStudent();
        String legacyHash = new BCryptPasswordEncoder().encode(PASSWORD); // no "{bcrypt}" prefix
        mongo.updateFirst(Query.query(Criteria.where("_id").is(student.getId())),
                new Update().set("password_hash", legacyHash), User.class);

        signIn();

        String storedHash = users.findById(student.getId()).orElseThrow().getPasswordHash();
        assertThat(storedHash).startsWith("{bcrypt}");
        assertThat(passwordEncoder.matches(PASSWORD, storedHash)).isTrue();
    }

    @Test
    void anAddressThatIsNotAUniversityAccountIsRefusedBeforeAnyLookup() throws Exception {
        login("someone@gmail.com", PASSWORD)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("INVALID_CREDENTIALS"));

        // Refused before the attempt counter: such an address can't lock anything.
        assertThat(redis.hasKey("login:attempts:" + Hashing.sha256Hex("someone@gmail.com"))).isFalse();
    }

    @Test
    void refreshReplacesTheTokenAndTheOldOneStopsWorking() throws Exception {
        createStudent();
        Session first = signIn();

        Session second = session(refresh(first.refreshCookie())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Session renewed."))
                .andExpect(jsonPath("$.data.user.email").value(EMAIL))
                .andReturn());

        assertThat(second.refreshCookie().getValue()).isNotEqualTo(first.refreshCookie().getValue());
        profile(second.accessToken()).andExpect(status().isOk());
        refresh(first.refreshCookie())
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("INVALID_REFRESH_TOKEN"));
        // Within the grace period that is treated as a second tab, so the session itself goes on.
        refresh(second.refreshCookie()).andExpect(status().isOk());
    }

    @Test
    void refreshIgnoresAnExpiredAccessTokenAndNeedsTheCookie() throws Exception {
        createStudent();
        Session session = signIn();

        mvc.perform(post("/api/v1/auth/refresh").cookie(session.refreshCookie())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer expired-or-junk"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/v1/auth/refresh"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("INVALID_REFRESH_TOKEN"));
    }

    @Test
    void logoutEndsThisDevicesSessionAtOnceAndNoOtherOne() throws Exception {
        createStudent();
        Session session = signIn();
        Session otherDevice = signIn();
        String sessionId = jwtSessionId(session.accessToken()); // read now: after logout the token is refused

        mvc.perform(post("/api/v1/auth/logout").cookie(session.refreshCookie()))
                .andExpect(status().isNoContent())
                .andExpect(cookie().maxAge(RefreshCookie.NAME, 0));

        profile(session.accessToken()) // not "in 15 minutes": now
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("UNAUTHENTICATED"));
        refresh(session.refreshCookie()).andExpect(status().isUnauthorized());
        profile(otherDevice.accessToken()).andExpect(status().isOk());
        refresh(otherDevice.refreshCookie()).andExpect(status().isOk());

        // Redis forgets the ended session once its last access token would have expired anyway (15 min + 60 s).
        assertThat(redis.getExpire("auth:ended-session:" + sessionId)).isBetween(950L, 960L);
        // Signing out twice, or without a cookie, is not an error.
        mvc.perform(post("/api/v1/auth/logout").cookie(session.refreshCookie())).andExpect(status().isNoContent());
        mvc.perform(post("/api/v1/auth/logout")).andExpect(status().isNoContent());
    }

    @Test
    void logoutAllEndsEverySessionOfTheUser() throws Exception {
        createStudent();
        Session laptop = signIn();
        Session phone = signIn();

        mvc.perform(post("/api/v1/auth/logout-all").header(HttpHeaders.AUTHORIZATION, "Bearer " + phone.accessToken()))
                .andExpect(status().isNoContent());

        refresh(laptop.refreshCookie()).andExpect(status().isUnauthorized());
        refresh(phone.refreshCookie()).andExpect(status().isUnauthorized());
        profile(laptop.accessToken()).andExpect(status().isUnauthorized());
        profile(phone.accessToken()).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/logout-all"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("UNAUTHENTICATED"));
    }

    @Test
    void jwksPublishesThePublicKeyOnly() throws Exception {
        mvc.perform(get("/.well-known/jwks.json"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("max-age=300")))
                .andExpect(jsonPath("$.success").doesNotExist()) // the RFC 7517 format, not our envelope
                .andExpect(jsonPath("$.keys.length()").value(1))
                .andExpect(jsonPath("$.keys[0].kid").value("test-key"))
                .andExpect(jsonPath("$.keys[0].kty").value("RSA"))
                .andExpect(jsonPath("$.keys[0].alg").value("RS256"))
                .andExpect(jsonPath("$.keys[0].use").value("sig"))
                .andExpect(jsonPath("$.keys[0].n").isNotEmpty())
                .andExpect(jsonPath("$.keys[0].d").doesNotExist())  // private parts
                .andExpect(jsonPath("$.keys[0].p").doesNotExist());
    }

    @Test
    void tokensThatAreForgedUnsignedForeignOrExpiredAreRejected() throws Exception {
        User student = createStudent();
        Instant now = Instant.now();

        String signedByAnotherKey = foreignEncoder().encode(JwtEncoderParameters.from(
                JwsHeader.with(SignatureAlgorithm.RS256).keyId("test-key").build(),
                claims(student, "campusconnect-api", now, now.plusSeconds(600)))).getTokenValue();
        String unsigned = base64Url("{\"alg\":\"none\"}") + "." + base64Url("""
                {"iss":"urn:campusconnect:user-service","aud":"campusconnect-api","sub":"%s","role":"ADMIN","iat":%d,"exp":%d}"""
                .formatted(student.getId(), now.getEpochSecond(), now.plusSeconds(600).getEpochSecond())) + ".";
        String fromAnotherIssuer = sign(JwtClaimsSet.from(claims(student, "campusconnect-api", now, now.plusSeconds(600)))
                .issuer("https://accounts.google.com").build());
        String forAnotherAudience = sign(claims(student, "some-other-api", now, now.plusSeconds(600)));
        String expired = sign(claims(student, "campusconnect-api", now.minusSeconds(1200), now.minusSeconds(300)));

        for (String token : List.of(signedByAnotherKey, unsigned, fromAnotherIssuer, forAnotherAudience, expired)) {
            profile(token)
                    .andExpect(status().isUnauthorized())
                    .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                    .andExpect(jsonPath("$.errorCode").value("UNAUTHENTICATED"));
        }
        profile(sign(claims(student, "campusconnect-api", now, now.plusSeconds(600)))).andExpect(status().isOk());
    }

    @Test
    void refreshTokensAreStoredOnlyAsHashesAndExpireByThemselves() throws Exception {
        createStudent();
        String refreshToken = signIn().refreshCookie().getValue();

        Document stored = mongo.getCollection("refresh_tokens").find().first();
        assertThat(stored.getString("token_hash")).isEqualTo(Hashing.sha256Hex(refreshToken)).isNotEqualTo(refreshToken);

        IndexInfo ttl = mongo.indexOps(RefreshToken.class).getIndexInfo().stream()
                .filter(index -> index.getName().equals("expires_at_ttl")).findFirst().orElseThrow();
        assertThat(ttl.getExpireAfter()).contains(Duration.ZERO);
    }

    @Test
    void aTokenWithoutASessionIsRejected() throws Exception {
        User student = createStudent();
        Instant now = Instant.now();

        String withoutSession = sign(JwtClaimsSet.builder()
                .issuer("urn:campusconnect:user-service")
                .audience(List.of("campusconnect-api"))
                .subject(student.getId())
                .claim("role", "STUDENT")
                .issuedAt(now)
                .expiresAt(now.plusSeconds(600))
                .build());

        profile(withoutSession).andExpect(status().isUnauthorized());
    }

    private String jwtSessionId(String accessToken) {
        return jwtDecoder.decode(accessToken).getClaimAsString("sid");
    }

    private String sign(JwtClaimsSet claims) {
        JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256).keyId("test-key").build();
        return ourEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    /** Valid claims, with a session that hasn't ended: only what a test changes can make them fail. */
    private static JwtClaimsSet claims(User user, String audience, Instant issuedAt, Instant expiresAt) {
        return JwtClaimsSet.builder()
                .issuer("urn:campusconnect:user-service")
                .audience(List.of(audience))
                .subject(user.getId())
                .claim("role", "STUDENT")
                .claim("sid", "a-session-that-has-not-ended")
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .build();
    }

    private static String base64Url(String json) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(json.getBytes(StandardCharsets.UTF_8));
    }

    /** An attacker's key: same kid, same claims, different signature. */
    private static JwtEncoder foreignEncoder() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair pair = generator.generateKeyPair();
        return NimbusJwtEncoder.withKeyPair((RSAPublicKey) pair.getPublic(), (RSAPrivateKey) pair.getPrivate())
                .jwkPostProcessor(key -> key.keyID("test-key"))
                .build();
    }
}
