package com.bridgelabz.labone.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Email settings (AUD-03). The SMTP server itself is set under {@code spring.mail}.
 *
 * @param enabled     off by default; nothing is sent unless it is on
 * @param from        sender address
 * @param frontendUrl address of the frontend, for the links in emails
 * @param retryDelay  wait before the second attempt when the mail server fails; the third waits twice as long
 */
@ConfigurationProperties(prefix = "app.email")
public record EmailProperties(boolean enabled, String from, String frontendUrl, Duration retryDelay) {

    public EmailProperties {
        if (enabled && (isBlank(from) || isBlank(frontendUrl))) {
            throw new IllegalStateException("MAIL_FROM and FRONTEND_URL must be set when MAIL_ENABLED is true");
        }
        frontendUrl = frontendUrl == null ? "" : frontendUrl.strip().replaceAll("/+$", "");
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
