package com.bridgelabz.labone.dto.email;

/**
 * An email the app can send (AUD-03): one record per template, with the values the template shows.
 */
public sealed interface EmailNotification permits TaskAssignedEmail, TaskBlockedEmail, TimesheetReturnedEmail {

    /** User ID of the person who gets the email; their name and address are read when it is sent. */
    String recipientId();
}
