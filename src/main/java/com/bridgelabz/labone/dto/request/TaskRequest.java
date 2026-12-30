package com.bridgelabz.labone.dto.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Request payload for creating a task (TSK-01); {@link TaskUpdateRequest} adds the version for updates.
 * The assignee and the status have their own endpoints.
 */
public class TaskRequest {

    @NotBlank(message = "Title is required")
    @Size(min = 3, max = 160, message = "Title must be between 3 and 160 characters")
    private String title;

    @Size(max = 2000, message = "Description must not exceed 2000 characters")
    private String description;

    // Names of existing skills. Optional: none on create, unchanged on update; an empty list removes them all
    @Size(max = 20, message = "A task can have at most 20 skills")
    private List<@NotBlank(message = "Skill name must not be blank") String> skills;

    // Optional: 4 hours on create, unchanged on update
    @DecimalMin(value = "0.5", message = "Estimate must be at least 0.5 hours")
    @DecimalMax(value = "500", message = "Estimate must not exceed 500 hours")
    @Digits(integer = 3, fraction = 1, message = "Estimate can have one decimal place")
    private BigDecimal estimateHours;

    // Optional: MEDIUM on create, unchanged on update
    @Pattern(regexp = "HIGH|MEDIUM|LOW", message = "Priority must be HIGH, MEDIUM or LOW")
    private String priority;

    private LocalDate startDate;

    @NotNull(message = "Due date is required")
    private LocalDate dueDate;

    public String getTitle() { return title; }
    // Stripped here so the length limits apply to what is stored
    public void setTitle(String title) { this.title = title == null ? null : title.strip(); }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public List<String> getSkills() { return skills; }
    public void setSkills(List<String> skills) { this.skills = skills; }

    public BigDecimal getEstimateHours() { return estimateHours; }
    public void setEstimateHours(BigDecimal estimateHours) { this.estimateHours = estimateHours; }

    public String getPriority() { return priority; }
    public void setPriority(String priority) { this.priority = priority; }

    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }

    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }
}
