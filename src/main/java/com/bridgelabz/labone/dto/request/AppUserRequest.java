
package com.bridgelabz.labone.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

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

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getDesignationCode() {
        return designationCode;
    }

    public void setDesignationCode(String designationCode) {
        this.designationCode = designationCode;
    }

    public String getLocationId() {
        return locationId;
    }

    public void setLocationId(String locationId) {
        this.locationId = locationId;
    }

    public String getCoeLabId() {
        return coeLabId;
    }

    public void setCoeLabId(String coeLabId) {
        this.coeLabId = coeLabId;
    }

    public String getBaseCode() {
        return baseCode;
    }

    public void setBaseCode(String baseCode) {
        this.baseCode = baseCode;
    }

    public String getManagerId() {
        return managerId;
    }

    public void setManagerId(String managerId) {
        this.managerId = managerId;
    }
}
