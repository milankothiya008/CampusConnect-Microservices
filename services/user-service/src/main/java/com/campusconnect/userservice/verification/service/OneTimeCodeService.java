package com.campusconnect.userservice.verification.service;

import com.campusconnect.userservice.common.error.BusinessException;
import com.campusconnect.userservice.common.error.ErrorCode;
import com.campusconnect.userservice.common.ratelimit.RateLimitResult;
import com.campusconnect.userservice.common.ratelimit.RateLimiter;
import com.campusconnect.userservice.common.util.Hashing;
import com.campusconnect.userservice.verification.config.OneTimeCodeProperties;
import com.campusconnect.userservice.verification.model.Purpose;
import com.campusconnect.userservice.verification.model.VerificationOutcome;
import com.campusconnect.userservice.verification.model.VerificationResult;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

@Service
public class OneTimeCodeService {

    private static final int CODE_LENGTH = 6;
    private static final int CODE_BOUND = 1_000_000;

    private static final RedisScript<Long> STORE_CODE = luaScript("redis/store-code.lua", Long.class);
    private static final RedisScript<List> VERIFY_CODE = luaScript("redis/verify-code.lua", List.class);

    private static final Duration ONE_HOUR = Duration.ofHours(1);

    private final StringRedisTemplate redis;
    private final RateLimiter rateLimiter;
    private final OneTimeCodeProperties properties;
    private final VerificationCodeSender sender;
    private final SecretKeySpec hmacKey;
    private final SecureRandom random = new SecureRandom();

    public OneTimeCodeService(StringRedisTemplate redis, RateLimiter rateLimiter, OneTimeCodeProperties properties,
                              VerificationCodeSender sender) {
        this.redis = redis;
        this.rateLimiter = rateLimiter;
        this.properties = properties;
        this.sender = sender;
        this.hmacKey = new SecretKeySpec(properties.hmacSecret().getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    public void issue(Purpose purpose, String subjectId, String email) {
        checkAndRecordSend(purpose, subjectId, email);
        String code = String.format("%0" + CODE_LENGTH + "d", random.nextInt(CODE_BOUND));
        redis.execute(STORE_CODE, List.of(codeKey(purpose, subjectId)),
                hash(purpose, subjectId, code), String.valueOf(properties.codeTtl().toMillis()));
        sender.sendCode(email, purpose, code, properties.codeTtl());
    }

    public void checkAndRecordSend(Purpose purpose, String subjectId, String email) {
        RateLimitResult cooldown = rateLimiter.tryConsume(cooldownKey(purpose, subjectId), 1, properties.resendCooldown());
        if (!cooldown.allowed()) {
            throw new BusinessException(ErrorCode.RESEND_TOO_SOON,
                    "Please wait " + cooldown.retryAfterSeconds() + " seconds before requesting another code.",
                    Map.of(BusinessException.RETRY_AFTER_SECONDS, cooldown.retryAfterSeconds()));
        }

        RateLimitResult hourly = rateLimiter.tryConsume(hourlySendKey(email), properties.maxCodesPerHour(), ONE_HOUR);
        if (!hourly.allowed()) {
            throw new BusinessException(ErrorCode.CODE_LIMIT_REACHED, ErrorCode.CODE_LIMIT_REACHED.defaultMessage(),
                    Map.of(BusinessException.RETRY_AFTER_SECONDS, hourly.retryAfterSeconds()));
        }
    }

    public VerificationResult verify(Purpose purpose, String subjectId, String code) {
        List<Long> result = runScript(VERIFY_CODE, List.of(codeKey(purpose, subjectId)),
                hash(purpose, subjectId, code), String.valueOf(properties.maxAttempts()));
        int attemptsLeft = result.get(1).intValue();
        return switch (result.get(0).intValue()) {
            case 1 -> new VerificationResult(VerificationOutcome.VERIFIED, 0);
            case 0 -> new VerificationResult(VerificationOutcome.WRONG_CODE, attemptsLeft);
            default -> new VerificationResult(VerificationOutcome.NO_ACTIVE_CODE, 0);
        };
    }

    private static String codeKey(Purpose purpose, String subjectId) {
        return "otp:code:" + purpose.keyName() + ":" + subjectId;
    }

    private static String cooldownKey(Purpose purpose, String subjectId) {
        return "otp:cooldown:" + purpose.keyName() + ":" + subjectId;
    }

    private static String hourlySendKey(String email) {
        return "otp:sent:" + Hashing.sha256Hex(email);
    }

    private String hash(Purpose purpose, String subjectId, String code) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(hmacKey);
            byte[] digest = mac.doFinal((purpose.keyName() + ":" + subjectId + ":" + code).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA256 is not available", e);
        }
    }

    private static <T> RedisScript<T> luaScript(String path, Class<T> resultType) {
        return RedisScript.of(new ClassPathResource(path), resultType);
    }

    @SuppressWarnings("unchecked")
    private List<Long> runScript(RedisScript<List> script, List<String> keys, String... args) {
        return (List<Long>) redis.execute(script, keys, (Object[]) args);
    }
}
