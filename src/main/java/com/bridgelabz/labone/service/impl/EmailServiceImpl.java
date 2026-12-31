package com.bridgelabz.labone.service.impl;

import com.bridgelabz.labone.config.EmailProperties;
import com.bridgelabz.labone.dto.email.EmailNotification;
import com.bridgelabz.labone.service.EmailService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

/**
 * Hands emails to {@link EmailSender} as events, which sends them after the commit on a background thread.
 */
@Service
public class EmailServiceImpl implements EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailServiceImpl.class);

    private final EmailProperties properties;
    private final ApplicationEventPublisher eventPublisher;

    public EmailServiceImpl(EmailProperties properties, ApplicationEventPublisher eventPublisher) {
        this.properties = properties;
        this.eventPublisher = eventPublisher;
    }

    @Override
    public void send(EmailNotification notification) {
        if (!properties.enabled()) {
            log.info("Email is off; skipped {} for user id={}",
                    notification.getClass().getSimpleName(), notification.recipientId());
            return;
        }
        eventPublisher.publishEvent(notification);
    }
}
