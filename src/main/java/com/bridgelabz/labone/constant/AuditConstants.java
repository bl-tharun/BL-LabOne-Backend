package com.bridgelabz.labone.constant;

/**
 * Values written to audit_log.action and audit_log.entity_type (NFR-06). The audit screen filters on these.
 */
public final class AuditConstants {

    // Actions
    public static final String CREATE = "CREATE";
    public static final String UPDATE = "UPDATE";
    public static final String DELETE = "DELETE";
    public static final String UPDATE_STATUS = "UPDATE_STATUS";
    public static final String UPDATE_SKILLS = "UPDATE_SKILLS";
    public static final String GOOGLE_SUBJECT_BOUND = "GOOGLE_SUBJECT_BOUND";
    public static final String DEV_SIGN_IN = "DEV_SIGN_IN";
    public static final String SUBMIT = "SUBMIT";
    public static final String ASSIGN = "ASSIGN";

    // Entity types (table names)
    public static final String ENTITY_APP_USER = "app_user";
    public static final String ENTITY_COE_LAB = "coe_lab";
    public static final String ENTITY_LOCATION = "location";
    public static final String ENTITY_TIMESHEET_DAY = "timesheet_day";
    public static final String ENTITY_TIMESHEET_ENTRY = "timesheet_entry";
    public static final String ENTITY_TASK = "task";
    public static final String ENTITY_PROJECT = "project";
    public static final String ENTITY_PROJECT_MEMBER = "project_member";

    private AuditConstants() {
    }
}
