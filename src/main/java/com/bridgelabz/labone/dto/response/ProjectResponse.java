package com.bridgelabz.labone.dto.response;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * @param plannedHoursWeek sum of the members' planned hours a week
 * @param version          send it back when updating the project; 409 if the project has changed since
 */
public record ProjectResponse(
        String id,
        String name,
        String type,
        String coeLabId,
        String coeLabName,
        String leadId,
        String leadName,
        String status,
        LocalDate startDate,
        LocalDate endDate,
        String description,
        int plannedHoursWeek,
        List<ProjectMemberResponse> members,
        String createdBy,
        Instant createdAt,
        Instant updatedAt,
        int version
) {
}
