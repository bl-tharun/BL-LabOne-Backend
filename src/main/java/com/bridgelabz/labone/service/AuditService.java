package com.bridgelabz.labone.service;

public interface AuditService {

    /**
     * @param action        verb: CREATE, UPDATE, DELETE, UPDATE_STATUS, UPDATE_SKILLS
     * @param entityType    table name: app_user, coe_lab, location
     * @param entityId      primary key of the changed row
     * @param subjectUserId app_user id the change is about (same as entityId for user rows, null otherwise)
     * @param summary       human-readable one-liner
     * @param before        state before the change, or null for creates
     * @param after         state after the change, or null for deletes
     */
    void log(String action, String entityType, String entityId,
             String subjectUserId, String summary, Object before, Object after);
}
