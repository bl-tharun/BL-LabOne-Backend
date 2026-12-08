package com.bridgelabz.labone.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
public class ProjectRequest {

    @NotBlank(message = "Project name is required")
    @Size(max = 180, message = "Project name cannot exceed 180 characters")
    private String name;

    @Size(max = 20, message = "Project type cannot exceed 20 characters")
    private String type;

    @Size(max = 36, message = "COE Lab ID cannot exceed 36 characters")
    private String coeLabId;

    @NotBlank(message = "Project lead ID is required")
    @Size(max = 36, message = "Lead ID cannot exceed 36 characters")
    private String leadId;

    @Size(max = 20, message = "Project status cannot exceed 20 characters")
    private String status;

    @NotNull(message = "Start date is required")
    private LocalDate startDate;

    @NotNull(message = "End date is required")
    private LocalDate endDate;
}