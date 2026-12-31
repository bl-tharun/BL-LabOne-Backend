package com.bridgelabz.labone.dto.email;

/**
 * A filled-in email template, ready to send.
 */
public record EmailContent(String subject, String html, String text) {
}
