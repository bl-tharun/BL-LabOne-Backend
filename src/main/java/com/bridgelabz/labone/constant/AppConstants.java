
package com.bridgelabz.labone.constant;

import java.time.ZoneId;
import java.util.Set;

public final class AppConstants {

    // API Version
    public static final String API = "/api/v1";

    // API Paths
    public static final String AUTH_API = API + "/auth";
    public static final String ME_API = API + "/me";
    public static final String APP_USER_API = API + "/users";
    public static final String DESIGNATION_API = API + "/designations";
    public static final String LOCATION_API = API + "/locations";
    public static final String COE_LAB_API = API + "/coe-labs";
    public static final String PROJECT_API = API + "/projects";
    // Test sign-in for frontend and QA, off in prod (D-49).
    public static final String DEV_SIGN_IN_API = AUTH_API + "/dev-sign-in";
    public static final String DEV_SIGN_IN_SECRET_HEADER = "X-Dev-Sign-In-Secret";

    // Designation / Role Codes
    public static final String ROLE_CEO = "CEO";
    public static final String ROLE_COO = "COO";
    public static final String ROLE_CTO = "CTO";
    public static final String ROLE_COE_HEAD = "COE_HEAD";

    // Role-based @PreAuthorize expressions
    // TODO: use designation permission (BLO-10)
    public static final String HAS_ROLE_LOCATION_ADMIN =
            "hasAnyRole('" + ROLE_CEO + "', '" + ROLE_COO + "')";
    // TODO: use designation permission (BLO-10)
    public static final String HAS_ROLE_COE_LAB_ADMIN =
            "hasAnyRole('" + ROLE_CEO + "', '" + ROLE_CTO + "')";

    public static final String ALL_LOCATIONS_CODE = "ALL";
    public static final String NO_LOCATION_CODE = "NONE";

    /**
     * Dates are stored in UTC and shown in IST (NFR-10).
     */
    public static final ZoneId ZONE_IST = ZoneId.of("Asia/Kolkata");

    /**
     * Daily timesheet target for everyone (D-22).
     */
    public static final int DAILY_TARGET_MINUTES = 7 * 60;

    /**
     * Projects and tasks are staffed from CoE Lab Head down (requirements section 2).
     */
    public static final Set<String> NOT_STAFFABLE_ROLES = Set.of(ROLE_CEO, ROLE_COO, ROLE_CTO);

    /**
     * Limits for a project member's planned hours a week (PRJ-02).
     */
    public static final int MIN_PLANNED_HOURS_WEEK = 1;
    public static final int MAX_PLANNED_HOURS_WEEK = 40;

    private AppConstants() {
    }
}
