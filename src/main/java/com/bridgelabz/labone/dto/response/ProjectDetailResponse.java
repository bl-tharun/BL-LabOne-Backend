package com.bridgelabz.labone.dto.response;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Project page (PRJ-03): the project with its KPIs and team. The task table comes from the Tasks API.
 *
 * @param plannedHoursWeek sum of the members' planned hours a week
 * @param weekStart        Monday of the current week in IST, the week of the team's logged hours
 * @param version          send it back when updating the project; 409 if the project has changed since
 */
public record ProjectDetailResponse(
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
        String createdBy,
        Instant createdAt,
        Instant updatedAt,
        ProjectKpiResponse kpis,
        LocalDate weekStart,
        List<ProjectTeamMemberResponse> team,
        int version
) {
}
