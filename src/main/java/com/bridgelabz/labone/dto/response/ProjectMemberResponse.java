package com.bridgelabz.labone.dto.response;

import java.time.Instant;

/** A project member with role and planned hours a week (PRJ-02). */
public record ProjectMemberResponse(
        String userId,
        String fullName,
        String designationCode,
        String locationId,
        String role,
        int plannedHoursWeek,
        boolean lead,
        Instant addedAt
) {
}
