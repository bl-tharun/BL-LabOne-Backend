package com.bridgelabz.labone.constant;

import java.time.ZoneId;

public final class AppConstants {

    public static final String API = "/api/v1";

    /**
     * Dates are stored in UTC and shown in IST (NFR-10).
     */
    public static final ZoneId ZONE_IST = ZoneId.of("Asia/Kolkata");

    /**
     * Daily timesheet target for everyone (D-22).
     */
    public static final int DAILY_TARGET_MINUTES = 7 * 60;

    private AppConstants() {
    }
}
