package com.bridgelabz.labone.dto.response.reports;

/**
 * Drill-down employee row returned when selecting a headcount card, location pill, or matrix cell.
 */
public record HeadcountEmployeeItemResponse(
        String id,
        String fullName,
        String email,
        String designationCode,
        String designationName,
        String locationCode,
        String locationName,
        String coeLabCode,
        String coeLabName,
        String managerName,
        Integer capacityHours,
        String status
) {
}
