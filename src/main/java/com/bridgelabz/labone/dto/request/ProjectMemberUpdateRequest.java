package com.bridgelabz.labone.dto.request;

import com.bridgelabz.labone.constant.AppConstants;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Request payload for changing a member's role and planned hours (PRJ-02).
 */
public class ProjectMemberUpdateRequest {

    @NotBlank(message = "Role is required")
    @Size(max = 100, message = "Role must not exceed 100 characters")
    private String role;

    @NotNull(message = "Planned hours a week is required")
    @Min(value = AppConstants.MIN_PLANNED_HOURS_WEEK, message = "Planned hours must be at least 1")
    @Max(value = AppConstants.MAX_PLANNED_HOURS_WEEK, message = "Planned hours must not exceed 40")
    private Short plannedHoursWeek;

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }

    public Short getPlannedHoursWeek() { return plannedHoursWeek; }
    public void setPlannedHoursWeek(Short plannedHoursWeek) { this.plannedHoursWeek = plannedHoursWeek; }
}
