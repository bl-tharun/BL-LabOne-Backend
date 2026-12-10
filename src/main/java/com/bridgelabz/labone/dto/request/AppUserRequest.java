package com.bridgelabz.labone.dto.request;

import jakarta.validation.constraints.*;
import java.time.LocalDate;

public class AppUserRequest {

    @NotBlank(message = "Email is required")
    @Email(message = "Enter a valid email address")
    @Size(max = 254, message = "Email cannot exceed 254 characters")
    private String email;

    @NotBlank(message = "Full name is required")
    @Size(max = 160, message = "Full name cannot exceed 160 characters")
    private String fullName;

    @NotBlank(message = "Designation code is required")
    @Size(max = 40, message = "Designation code cannot exceed 40 characters")
    private String designationCode;

    private String locationId;
    private String coeLabId;

    @Size(max = 40, message = "Base code cannot exceed 40 characters")
    private String baseCode;

    private String managerId;

    @Size(max = 160, message = "Qualification cannot exceed 160 characters")
    private String qualification;

    @Size(max = 160, message = "Branch cannot exceed 160 characters")
    private String branch;

    @Min(value = 0, message = "Total experience months cannot be negative")
    private Short totalExpMonths;

    @Min(value = 0, message = "BridgeLabz experience months cannot be negative")
    private Short blExpMonths;

    private LocalDate joinedOn;

    @Min(value = 1, message = "Capacity hours must be at least 1")
    @Max(value = 60, message = "Capacity hours cannot exceed 60")
    private Short capacityHours;

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public String getDesignationCode() { return designationCode; }
    public void setDesignationCode(String designationCode) { this.designationCode = designationCode; }

    public String getLocationId() { return locationId; }
    public void setLocationId(String locationId) { this.locationId = locationId; }

    public String getCoeLabId() { return coeLabId; }
    public void setCoeLabId(String coeLabId) { this.coeLabId = coeLabId; }

    public String getBaseCode() { return baseCode; }
    public void setBaseCode(String baseCode) { this.baseCode = baseCode; }

    public String getManagerId() { return managerId; }
    public void setManagerId(String managerId) { this.managerId = managerId; }

    public String getQualification() { return qualification; }
    public void setQualification(String qualification) { this.qualification = qualification; }

    public String getBranch() { return branch; }
    public void setBranch(String branch) { this.branch = branch; }

    public Short getTotalExpMonths() { return totalExpMonths; }
    public void setTotalExpMonths(Short totalExpMonths) { this.totalExpMonths = totalExpMonths; }

    public Short getBlExpMonths() { return blExpMonths; }
    public void setBlExpMonths(Short blExpMonths) { this.blExpMonths = blExpMonths; }

    public LocalDate getJoinedOn() { return joinedOn; }
    public void setJoinedOn(LocalDate joinedOn) { this.joinedOn = joinedOn; }

    public Short getCapacityHours() { return capacityHours; }
    public void setCapacityHours(Short capacityHours) { this.capacityHours = capacityHours; }
}
