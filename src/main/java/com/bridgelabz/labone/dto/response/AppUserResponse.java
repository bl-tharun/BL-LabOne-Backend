package com.bridgelabz.labone.dto.response;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public class AppUserResponse {

    private String id;
    private String email;
    private String fullName;
    private String designationCode;
    private String locationId;
    private String coeLabId;
    private String baseCode;
    private String managerId;
    private String qualification;
    private String branch;
    private Short totalExpMonths;
    private Short blExpMonths;
    private LocalDate joinedOn;
    private Short capacityHours;
    private String status;
    private List<UserSkillResponse> skills;
    private Instant createdAt;
    private Instant updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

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

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public List<UserSkillResponse> getSkills() { return skills; }
    public void setSkills(List<UserSkillResponse> skills) { this.skills = skills; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
