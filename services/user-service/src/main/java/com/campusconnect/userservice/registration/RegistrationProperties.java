
package com.campusconnect.userservice.registration;

import com.campusconnect.userservice.user.AccountType;


import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "app.registration")
public class RegistrationProperties {

    private Map<AccountType, EmailRule> emailRules = new HashMap<>();

    @Getter
    @Setter
    public static class EmailRule {

        private String pattern;

        private String[] allowedEmails;
    }
}
