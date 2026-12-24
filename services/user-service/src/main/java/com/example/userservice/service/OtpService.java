
package com.example.userservice.service;

import com.example.userservice.config.OtpProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class OtpService {

    private final StringRedisTemplate redisTemplate;
    private final OtpProperties otpProperties;
    private final EmailService emailService;

    private final SecureRandom secureRandom = new SecureRandom();

    private static final String OTP_KEY_PREFIX = "auth:otp:";
    private static final String ATTEMPTS_KEY_PREFIX = "auth:otp:attempts:";
    private static final String COOLDOWN_KEY_PREFIX = "auth:otp:cooldown:";
    private static final String RESEND_KEY_PREFIX = "auth:otp:resend:";

    private static final DefaultRedisScript<Long> VERIFY_SCRIPT =
            new DefaultRedisScript<>("""
                    local stored = redis.call('GET', KEYS[1])

                    if not stored then
                        return -1
                    end

                    local attempts = tonumber(redis.call('GET', KEYS[2]) or '0')

                    if attempts >= tonumber(ARGV[2]) then
                        redis.call('DEL', KEYS[1])
                        redis.call('DEL', KEYS[2])
                        return -2
                    end

                    if stored == ARGV[1] then
                        redis.call('DEL', KEYS[1])
                        redis.call('DEL', KEYS[2])
                        return 1
                    end

                    attempts = redis.call('INCR', KEYS[2])

                    if attempts == 1 then
                        redis.call('EXPIRE', KEYS[2], ARGV[3])
                    end

                    if attempts >= tonumber(ARGV[2]) then
                        redis.call('DEL', KEYS[1])
                        redis.call('DEL', KEYS[2])
                        return -2
                    end

                    return 0
                    """, Long.class);

    public void generateAndSendOtp(String email) {

        String normalizedEmail = normalizeEmail(email);
        String key = emailKey(normalizedEmail);

        Boolean cooldownExists = redisTemplate.hasKey(
                COOLDOWN_KEY_PREFIX + key
        );

        if (Boolean.TRUE.equals(cooldownExists)) {
            throw new IllegalStateException(
                    "Please wait before requesting another OTP"
            );
        }

        String resendKey = RESEND_KEY_PREFIX + key;

        Long resendCount = redisTemplate.opsForValue().increment(resendKey);

        if (resendCount == 1) {
            redisTemplate.expire(resendKey, Duration.ofHours(1));
        }

        if (resendCount > otpProperties.getResendMaxPerHour()) {
            throw new IllegalStateException(
                    "OTP resend limit exceeded. Try again later."
            );
        }

        String otp = generateOtp();

        String hashedOtp = hashOtp(normalizedEmail, otp);

        redisTemplate.opsForValue().set(
                OTP_KEY_PREFIX + key,
                hashedOtp,
                otpProperties.getExpiration()
        );

        redisTemplate.opsForValue().set(
                ATTEMPTS_KEY_PREFIX + key,
                "0",
                otpProperties.getExpiration()
        );

        redisTemplate.opsForValue().set(
                COOLDOWN_KEY_PREFIX + key,
                "1",
                otpProperties.getResendCooldown()
        );

        emailService.sendVerificationOtp(normalizedEmail, otp);
    }

    public boolean verifyOtp(String email, String otp) {

        String normalizedEmail = normalizeEmail(email);
        String key = emailKey(normalizedEmail);

        String hashedOtp = hashOtp(normalizedEmail, otp);

        Long result = redisTemplate.execute(
                VERIFY_SCRIPT,
                List.of(
                        OTP_KEY_PREFIX + key,
                        ATTEMPTS_KEY_PREFIX + key
                ),
                hashedOtp,
                String.valueOf(otpProperties.getMaxAttempts()),
                String.valueOf(otpProperties.getExpiration().toSeconds())
        );

        if (result == null) {
            throw new IllegalStateException(
                    "Unable to verify OTP"
            );
        }

        return result == 1;
    }

    private String generateOtp() {

        int length = otpProperties.getLength();

        int bound = (int) Math.pow(10, length);

        int number = secureRandom.nextInt(bound);

        return String.format("%0" + length + "d", number);
    }

    private String hashOtp(String email, String otp) {

        try {
            Mac mac = Mac.getInstance("HmacSHA256");

            SecretKeySpec key = new SecretKeySpec(
                    otpProperties.getHmacSecret()
                            .getBytes(StandardCharsets.UTF_8),
                    "HmacSHA256"
            );

            mac.init(key);

            byte[] result = mac.doFinal(
                    (email + ":" + otp).getBytes(StandardCharsets.UTF_8)
            );

            return HexFormat.of().formatHex(result);

        } catch (Exception ex) {
            throw new IllegalStateException(
                    "Unable to hash OTP",
                    ex
            );
        }
    }

    private String emailKey(String email) {

        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(email.getBytes(StandardCharsets.UTF_8));

            return HexFormat.of().formatHex(hash);

        } catch (Exception ex) {
            throw new IllegalStateException(
                    "Unable to generate OTP key",
                    ex
            );
        }
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase();
    }
}
