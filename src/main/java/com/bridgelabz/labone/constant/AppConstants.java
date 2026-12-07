
package com.bridgelabz.labone.constant;

import java.time.ZoneId;

public final class AppConstants {

    // API Version
    public static final String API = "/api/v1";

    // API Paths
    public static final String APP_USER_API = API + "/app-users";
    public static final String DESIGNATION_API = API + "/designations";
    public static final String LOCATION_API = API + "/locations";
    public static final String COE_LAB_API = API + "/coe-labs";
    // Timesheet Day API
    public static final String TIMESHEET_DAY_API = API + "/timesheet-days";
    // Timesheet Entry API
    public static final String TIMESHEET_ENTRY_API = API + "/timesheet-entries";
    public static final String PROJECT_API = API + "/projects";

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
