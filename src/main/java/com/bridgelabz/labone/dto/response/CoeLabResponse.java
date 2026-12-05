
package com.bridgelabz.labone.dto.response;

import java.time.LocalDateTime;

public class CoeLabResponse {

    private String id;
    private String code;
    private String name;
    private String university;
    private String locationId;
    private String headUserId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public CoeLabResponse() {
    }

    public CoeLabResponse(String id, String code, String name,
                          String university, String locationId,
                          String headUserId, LocalDateTime createdAt,
                          LocalDateTime updatedAt) {
        this.id = id;
        this.code = code;
        this.name = name;
        this.university = university;
        this.locationId = locationId;
        this.headUserId = headUserId;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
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

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
