package com.bridgelabz.labone.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Locale;
import java.util.UUID;

@Entity
@Table(name = "app_user")
public class AppUser {

    @Id
    @JdbcTypeCode(SqlTypes.CHAR) // CHAR(36) column; Hibernate would expect VARCHAR
    @Column(name = "id", length = 36, nullable = false)
    private String id;

    @Column(name = "email", length = 254, nullable = false, unique = true)
    private String email;

    @Column(name = "full_name", length = 160, nullable = false)
    private String fullName;

    @Column(name = "designation_code", length = 40, nullable = false)
    private String designationCode;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "location_id", length = 36)
    private String locationId;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "coe_lab_id", length = 36)
    private String coeLabId;

    @Column(name = "base_code", length = 40)
    private String baseCode;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "manager_id", length = 36)
    private String managerId;

    @Column(name = "qualification", length = 160)
    private String qualification;

    @Column(name = "branch", length = 160)
    private String branch;

    @Column(name = "total_exp_months")
    private Short totalExpMonths;

    @Column(name = "bl_exp_months")
    private Short blExpMonths;

    @Column(name = "joined_on")
    private LocalDate joinedOn;

    @Column(name = "capacity_hours", nullable = false)
    private Short capacityHours = 40;

    @Column(name = "status", length = 20, nullable = false)
    private String status = "ACTIVE";

    @Column(name = "google_subject", length = 255, unique = true)
    private String googleSubject;

    @Column(name = "last_login_at")
    private Instant lastLoginAt;

    @Column(name = "created_at", updatable = false,
            columnDefinition = "TIMESTAMP DEFAULT CURRENT_TIMESTAMP")
    private Instant createdAt;

    @Column(name = "updated_at",
            columnDefinition = "TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP")
    private Instant updatedAt;

    public AppUser() {
    }

    @PrePersist
    public void prePersist() {
        if (this.id == null) {
            this.id = UUID.randomUUID().toString();
        }
        if (this.status == null || this.status.isBlank()) {
            this.status = "ACTIVE";
        }
        if (this.capacityHours == null) {
            this.capacityHours = 40;
        }
        this.createdAt = Instant.now();
        this.updatedAt = Instant.now();
    }

    @PreUpdate
    public void preUpdate() {
        this.updatedAt = Instant.now();
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getEmail() { return email; }

    public void setEmail(String email) {
        // V1 schema uses utf8mb4_bin (case-sensitive), so normalize all stored emails to lower-case.
        this.email = email == null ? null : email.strip().toLowerCase(Locale.ROOT);
    }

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

    public String getGoogleSubject() { return googleSubject; }
    public void setGoogleSubject(String googleSubject) { this.googleSubject = googleSubject; }

    public Instant getLastLoginAt() { return lastLoginAt; }
    public void setLastLoginAt(Instant lastLoginAt) { this.lastLoginAt = lastLoginAt; }

    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
