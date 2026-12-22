package com.bridgelabz.labone.dto.request;

import com.bridgelabz.labone.constant.AppConstants;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Request payload for creating a project (PRJ-01); {@link ProjectUpdateRequest} adds the version for updates.
 */
public class ProjectRequest {

    @NotBlank(message = "Project name is required")
    @Size(max = 180, message = "Project name must not exceed 180 characters")
    private String name;

    // Optional: INTERNAL on create, unchanged on update
    @Pattern(regexp = "INTERNAL|CLIENT", message = "Type must be INTERNAL or CLIENT")
    private String type;

    @Size(max = 36, message = "CoE lab ID must not exceed 36 characters")
    private String coeLabId;

    @NotBlank(message = "Project lead is required")
    @Size(max = 36, message = "Lead ID must not exceed 36 characters")
    private String leadId;

    // Used only when the lead is added as a member by this request
    @Min(value = AppConstants.MIN_PLANNED_HOURS_WEEK, message = "Lead planned hours must be at least 1")
    @Max(value = AppConstants.MAX_PLANNED_HOURS_WEEK, message = "Lead planned hours must not exceed 40")
    private Short leadPlannedHoursWeek;

    // Optional: PLANNING on create, unchanged on update
    @Pattern(regexp = "PLANNING|ACTIVE|ON_HOLD|COMPLETED",
            message = "Status must be PLANNING, ACTIVE, ON_HOLD or COMPLETED")
    private String status;

    @NotNull(message = "Start date is required")
    private LocalDate startDate;

    @NotNull(message = "End date is required")
    private LocalDate endDate;

    @Size(max = 2000, message = "Description must not exceed 2000 characters")
    private String description;

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public String getCoeLabId() { return coeLabId; }
    public void setCoeLabId(String coeLabId) { this.coeLabId = coeLabId; }

    public String getLeadId() { return leadId; }
    public void setLeadId(String leadId) { this.leadId = leadId; }

    public Short getLeadPlannedHoursWeek() { return leadPlannedHoursWeek; }
    public void setLeadPlannedHoursWeek(Short leadPlannedHoursWeek) { this.leadPlannedHoursWeek = leadPlannedHoursWeek; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }

    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
}
