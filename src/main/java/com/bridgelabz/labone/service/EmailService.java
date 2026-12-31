package com.bridgelabz.labone.service;

import com.bridgelabz.labone.dto.email.EmailNotification;

/**
 * Sends the app's notification emails (AUD-03).
 */
public interface EmailService {

    /**
     * Queues an email and returns at once. Inside a transaction it is sent only after the commit, so a rolled-back
     * change never sends one. Sending happens in the background: a mail failure is logged and never reaches the caller.
     */
    void send(EmailNotification notification);
}
