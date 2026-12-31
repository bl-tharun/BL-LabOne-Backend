package com.bridgelabz.labone.service.impl;

import com.bridgelabz.labone.config.EmailProperties;
import com.bridgelabz.labone.dto.email.EmailContent;
import com.bridgelabz.labone.dto.email.EmailNotification;
import com.bridgelabz.labone.entity.AppUser;
import com.bridgelabz.labone.repository.AppUserRepository;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.core.retry.RetryException;
import org.springframework.core.retry.RetryPolicy;
import org.springframework.core.retry.RetryTemplate;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Sends one email over SMTP on a background thread. Logs name users by ID only, never by email address (NFR-07).
 */
@Component
public class EmailSender {

    private static final Logger log = LoggerFactory.getLogger(EmailSender.class);
    private static final String SENDER_NAME = "LabOne";
    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final int MAX_RETRIES = 2;

    private final EmailProperties properties;
    private final EmailTemplateRenderer renderer;
    private final AppUserRepository appUserRepository;
    private final JavaMailSender mailSender;
    private final RetryTemplate retryTemplate;

    public EmailSender(EmailProperties properties, EmailTemplateRenderer renderer,
            AppUserRepository appUserRepository, JavaMailSender mailSender) {
        this.properties = properties;
        this.renderer = renderer;
        this.appUserRepository = appUserRepository;
        this.mailSender = mailSender;
        // Only failures to send are worth retrying; a wrong password stays wrong.
        this.retryTemplate = new RetryTemplate(RetryPolicy.builder()
                .includes(MailSendException.class)
                .maxRetries(MAX_RETRIES)
                .delay(properties.retryDelay())
                .multiplier(2)
                .build());
    }

    @Async("applicationTaskExecutor")
    @TransactionalEventListener(fallbackExecution = true)
    public void onNotification(EmailNotification notification) {
        String type = notification.getClass().getSimpleName();
        String userId = notification.recipientId();
        String address = null;
        try {
            AppUser recipient = appUserRepository.findById(userId).orElse(null);
            if (recipient == null || !STATUS_ACTIVE.equals(recipient.getStatus())) {
                log.info("Skipped {}: user id={} is missing or not active", type, userId);
                return;
            }
            address = recipient.getEmail();
            MimeMessage message = createMessage(address, renderer.render(notification, recipient.getFullName()));
            retryTemplate.execute(() -> {
                mailSender.send(message);
                return null;
            });
            log.info("Sent {} to user id={}", type, userId);
        } catch (Exception e) {
            // Nobody waits for the result, so this is the last place that can report it.
            log.error("Could not send {} to user id={}: {}", type, userId, describe(e, address));
        }
    }

    private MimeMessage createMessage(String address, EmailContent content)
            throws MessagingException, UnsupportedEncodingException {
        MimeMessage message = mailSender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
        helper.setFrom(properties.from(), SENDER_NAME);
        helper.setTo(address);
        helper.setSubject(content.subject());
        helper.setText(content.text(), content.html());
        // Stops out-of-office replies to the sender account (RFC 3834).
        message.setHeader("Auto-Submitted", "auto-generated");
        return message;
    }

    /** The cause without the recipient's address, which mail servers repeat in their error messages. */
    private static String describe(Exception e, String address) {
        Throwable error = e instanceof RetryException && e.getCause() != null ? e.getCause() : e;
        String description = error.getClass().getSimpleName() + ": " + NestedExceptionUtils.getMostSpecificCause(error);
        return address == null ? description : description.replace(address, "<recipient>");
    }
}
