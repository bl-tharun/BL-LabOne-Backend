package com.bridgelabz.labone.dto.response;

/**
 * Authenticated caller identity, designation, scope, and home page returned by GET /api/v1/me (AUTH-03, NFR-07).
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

    public record ScopeSummary(String level, String locationId, String coeLabId) {
    }
}
