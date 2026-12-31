package com.bridgelabz.labone.util;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;

/** Working-day rules: Monday to Saturday, in IST (NFR-10). */
public final class WorkingDays {

    /** Daily logs must be submitted by this time IST (TS-09). */
    private static final LocalTime DAILY_CUTOFF_IST = LocalTime.of(19, 30);

    private WorkingDays() {
    }

    /** The latest working day whose daily-log cut-off has passed. */
    public static LocalDate lastPastCutoff(ZonedDateTime nowIst) {
        LocalDate date = nowIst.toLocalDate();
        if (nowIst.toLocalTime().isBefore(DAILY_CUTOFF_IST)) {
            date = date.minusDays(1);
        }
        return date.getDayOfWeek() == DayOfWeek.SUNDAY ? date.minusDays(1) : date;
    }
}
