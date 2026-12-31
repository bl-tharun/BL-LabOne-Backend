package com.bridgelabz.labone.dto.email;

import java.time.LocalDate;

/**
 * Tells an engineer that a submitted day was returned for changes.
 *
 * @param recipientId    the engineer whose day it is
 * @param returnedByName full name of the reviewer
 * @param note           the reviewer's note (TS-06)
 */
public record TimesheetReturnedEmail(
        String recipientId,
        LocalDate workDate,
        String returnedByName,
        String note
) implements EmailNotification {
}
