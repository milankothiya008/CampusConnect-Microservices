package com.campusconnect.userservice.verification;

import com.campusconnect.userservice.common.error.BusinessException;
import com.campusconnect.userservice.common.error.ErrorCode;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

/**
 * Six-digit one-time codes, sent by email: issue, throttle and verify (F01 decision D9).
 *
 * <p>Reusable: registration uses it today with {@link Purpose#REGISTRATION}, password reset will use it
 * with {@link Purpose#PASSWORD_RESET}. A "subject" is whatever the code is for, e.g. one pending
 * registration.
 *
 * <p>Security properties:
 * <ul>
 *   <li>Only an HMAC hash of each code is stored, so reading Redis doesn't reveal any code.</li>
 *   <li>The hash includes purpose and subject, so a code is useless for anything else.</li>
 *   <li>Each check-and-update runs as one Lua script in Redis (atomic): no race conditions,
 *       and every instance of this service shares the same counters (stateless service, decision D16).</li>
 * </ul>
 */
@Service
public class OneTimeCodeService {

    private static final int CODE_LENGTH = 6;
    private static final int CODE_BOUND = 1_000_000; // 10^CODE_LENGTH

    private static final RedisScript<List> RESERVE_SEND = luaScript("redis/reserve-send.lua", List.class);
    private static final RedisScript<Long> STORE_CODE = luaScript("redis/store-code.lua", Long.class);
    private static final RedisScript<List> VERIFY_CODE = luaScript("redis/verify-code.lua", List.class);

    private final StringRedisTemplate redis;
    private final OneTimeCodeProperties properties;
    private final VerificationCodeSender sender;
    private final SecretKeySpec hmacKey;
    private final SecureRandom random = new SecureRandom();

    public OneTimeCodeService(StringRedisTemplate redis, OneTimeCodeProperties properties,
                              VerificationCodeSender sender) {
        this.redis = redis;
        this.properties = properties;
        this.sender = sender;
        this.hmacKey = new SecretKeySpec(properties.hmacSecret().getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    /**
     * Creates a new code for {@code subjectId}, stores its hash and emails it to {@code email}.
     * An older code of the same subject stops working.
     *
     * @throws BusinessException {@code RESEND_TOO_SOON} or {@code CODE_LIMIT_REACHED}
     */
    public void issue(Purpose purpose, String subjectId, String email) {
        reserveSend(purpose, subjectId, email);
        String code = String.format("%0" + CODE_LENGTH + "d", random.nextInt(CODE_BOUND));
        redis.execute(STORE_CODE, List.of(codeKey(purpose, subjectId)),
                hash(purpose, subjectId, code), String.valueOf(properties.codeTtl().toMillis()));
        sender.sendCode(email, purpose, code, properties.codeTtl());
    }

    /**
     * Applies the same limits as {@link #issue}, without creating a code.
     * Registration uses it when it must look exactly like a normal sign-up but send no code (decision D7).
     *
     * @throws BusinessException {@code RESEND_TOO_SOON} or {@code CODE_LIMIT_REACHED}
     */
    public void reserveSend(Purpose purpose, String subjectId, String email) {
        List<Long> result = runScript(RESERVE_SEND,
                List.of(cooldownKey(purpose, subjectId), sentCounterKey(email)),
                String.valueOf(properties.resendCooldown().toSeconds()),
                String.valueOf(properties.maxCodesPerHour()));
        long status = result.get(0);
        long retryAfterSeconds = result.get(1);
        if (status == 2) {
            throw new BusinessException(ErrorCode.RESEND_TOO_SOON,
                    "Please wait " + retryAfterSeconds + " seconds before requesting another code.",
                    Map.of(BusinessException.RETRY_AFTER_SECONDS, retryAfterSeconds));
        }
        if (status == 3) {
            throw new BusinessException(ErrorCode.CODE_LIMIT_REACHED, ErrorCode.CODE_LIMIT_REACHED.defaultMessage(),
                    Map.of(BusinessException.RETRY_AFTER_SECONDS, retryAfterSeconds));
        }
    }

    /** Checks {@code code}. A correct code works once; too many wrong ones delete it. */
    public VerificationResult verify(Purpose purpose, String subjectId, String code) {
        List<Long> result = runScript(VERIFY_CODE, List.of(codeKey(purpose, subjectId)),
                hash(purpose, subjectId, code), String.valueOf(properties.maxAttempts()));
        int attemptsLeft = result.get(1).intValue();
        return switch (result.get(0).intValue()) {
            case 1 -> new VerificationResult(VerificationResult.Outcome.VERIFIED, 0);
            case 0 -> new VerificationResult(VerificationResult.Outcome.WRONG_CODE, attemptsLeft);
            default -> new VerificationResult(VerificationResult.Outcome.NO_ACTIVE_CODE, 0);
        };
    }

    // --- Redis keys -------------------------------------------------------------------------------

    private static String codeKey(Purpose purpose, String subjectId) {
        return "otp:code:" + purpose.key() + ":" + subjectId;
    }

    private static String cooldownKey(Purpose purpose, String subjectId) {
        return "otp:cooldown:" + purpose.key() + ":" + subjectId;
    }

    /** Hashed, so email addresses never appear in Redis key names (or in Redis monitoring tools). */
    private static String sentCounterKey(String email) {
        return "otp:sent:" + sha256(email);
    }

    // --- Hashing ----------------------------------------------------------------------------------

    private String hash(Purpose purpose, String subjectId, String code) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256"); // a Mac object is not thread-safe: one per call
            mac.init(hmacKey);
            byte[] digest = mac.doFinal((purpose.key() + ":" + subjectId + ":" + code).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA256 is not available", e);
        }
    }

    private static String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }

    // --- Lua scripts (src/main/resources/redis/*.lua) ---------------------------------------------

    private static <T> RedisScript<T> luaScript(String path, Class<T> resultType) {
        return RedisScript.of(new ClassPathResource(path), resultType);
    }

    /** The scripts return a Lua table, which arrives in Java as a list of numbers. */
    @SuppressWarnings("unchecked")
    private List<Long> runScript(RedisScript<List> script, List<String> keys, String... args) {
        return (List<Long>) redis.execute(script, keys, (Object[]) args);
    }
}
