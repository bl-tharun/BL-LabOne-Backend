
package com.bridgelabz.labone.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class CoeLabRequest {

    @NotBlank(message = "CoE Lab code is required")
    @Size(max = 40, message = "CoE Lab code cannot exceed 40 characters")
    private String code;

    @NotBlank(message = "CoE Lab name is required")
    @Size(max = 120, message = "CoE Lab name cannot exceed 120 characters")
    private String name;

    @NotBlank(message = "University is required")
    @Size(max = 160, message = "University cannot exceed 160 characters")
    private String university;

    @NotBlank(message = "Location ID is required")
    @Size(max = 36, message = "Location ID cannot exceed 36 characters")
    private String locationId;

    @Size(max = 36, message = "Head user ID cannot exceed 36 characters")
    private String headUserId;

    public CoeLabRequest() {
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getUniversity() {
        return university;
    }

    public void setUniversity(String university) {
        this.university = university;
    }

    public String getLocationId() {
        return locationId;
    }

    public void setLocationId(String locationId) {
        this.locationId = locationId;
    }

    public String getHeadUserId() {
        return headUserId;
    }

    public void setHeadUserId(String headUserId) {
        this.headUserId = headUserId;
    }
}
