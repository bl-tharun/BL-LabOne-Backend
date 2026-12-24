package com.bridgelabz.labone.dto.response;

import java.util.Set;

/**
 * Per-request resolved authorization and visibility scope for an active caller (AUTH-03).
 *
 * @param userId          caller's user ID
 * @param designationCode caller's designation code
 * @param rank            caller's seniority rank ({@code nrank}); used only for seniority checks
 * @param scopeLevel      resolved scope level from {@code Designation.scopeLevel}
 * @param permissions     capability keys granted to the caller's designation
 * @param locationId      caller's location ID (nullable)
 * @param coeLabId        caller's CoE lab ID (nullable)
 * @param orgWide         true when the caller has organization-wide visibility
 * @param visibleUserIds  explicitly visible user IDs (empty when {@code orgWide} is true)
 * @param directReportIds immediate direct report user IDs ({@code manager_id = userId})
 * @param ledProjectIds   project IDs where the caller is {@code lead_id}
 */
public record ScopeContext(
        String userId,
        String designationCode,
        short rank,
        String scopeLevel,
        Set<String> permissions,
        String locationId,
        String coeLabId,
        boolean orgWide,
        Set<String> visibleUserIds,
        Set<String> directReportIds,
        Set<String> ledProjectIds
) {
    private static final String SCOPE_BELOW_CTO = "BELOW_CTO";
    private static final String SCOPE_COE_LAB_AND_REPORTING_LINE = "COE_LAB_AND_REPORTING_LINE";

    public ScopeContext {
        permissions = permissions != null ? Set.copyOf(permissions) : Set.of();
        visibleUserIds = visibleUserIds != null ? Set.copyOf(visibleUserIds) : Set.of();
        directReportIds = directReportIds != null ? Set.copyOf(directReportIds) : Set.of();
        ledProjectIds = ledProjectIds != null ? Set.copyOf(ledProjectIds) : Set.of();
    }

    /** The CTO is not org-wide for people but works with any project, so {@code orgWide} alone is not enough. */
    public boolean managesAllProjects() {
        return orgWide || SCOPE_BELOW_CTO.equals(scopeLevel);
    }

    /** The CoE lab whose projects the caller sees whoever works on them; null when there is none. */
    public String wholeCoeLabId() {
        return SCOPE_COE_LAB_AND_REPORTING_LINE.equals(scopeLevel) ? coeLabId : null;
    }
}
