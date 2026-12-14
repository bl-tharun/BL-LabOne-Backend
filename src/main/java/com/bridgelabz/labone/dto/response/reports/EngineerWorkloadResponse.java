package com.bridgelabz.labone.dto.response.reports;

/**
 * Per-engineer workload, planned allocation, logged actual hours, utilisation %, and task/project counts.
 */
public record EngineerWorkloadResponse(
        String userId,
        String fullName,
        String email,
        String designationCode,
        String designationName,
        String locationName,
        String coeLabName,
        int capacityHours,
        int plannedHoursWeek,
        double actualHours,
        double utilisationPercent,
        double classHours,
        long classSessions,
        long activeProjectsCount,
        long openTasksCount,
        boolean overCapacity,
        boolean underCapacity
) {
}
