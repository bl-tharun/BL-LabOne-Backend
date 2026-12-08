package com.bridgelabz.labone.dto.response;

/**
 * Authenticated caller identity, designation, resolved §2 scope, and home page returned by GET /api/v1/me.
 */
public record MeResponse(
        String id,
        String fullName,
        String email,
        DesignationSummary designation,
        ScopeSummary scope,
        String homePage
) {

    public record DesignationSummary(String code, String name, short rank, boolean logsTime) {
    }

    public record ScopeSummary(String level, String description, String locationId, String coeLabId) {
    }
}
