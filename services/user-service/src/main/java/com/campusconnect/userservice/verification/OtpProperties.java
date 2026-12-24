
package com.campusconnect.userservice.verification;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "app.otp")
public class OtpProperties {

    private int length = 6;

    private Duration expiration = Duration.ofMinutes(5);

    private int maxAttempts = 5;

    private Duration resendCooldown = Duration.ofSeconds(60);

    private int resendMaxPerHour = 5;

    private String hmacSecret;
}
