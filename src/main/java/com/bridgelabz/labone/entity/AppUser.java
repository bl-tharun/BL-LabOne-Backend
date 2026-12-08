
package com.bridgelabz.labone.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Id;
import jakarta.persistence.Column;
import jakarta.persistence.PrePersist;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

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

    @Column(name = "status", length = 20, nullable = false)
    private String status = "ACTIVE";

    @Column(name = "google_subject", length = 255, unique = true)
    private String googleSubject;

    @Column(name = "last_login_at")
    private Instant lastLoginAt;

    public AppUser() {
    }

    @PrePersist
    public void generateId() {
        if (this.id == null) {
            this.id = UUID.randomUUID().toString();
        }
        if (this.status == null || this.status.isBlank()) {
            this.status = "ACTIVE";
        }
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        // V1 schema uses utf8mb4_bin (case-sensitive), so normalize all stored emails to lower-case.
        this.email = email == null ? null : email.strip().toLowerCase(Locale.ROOT);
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

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getGoogleSubject() {
        return googleSubject;
    }

    public void setGoogleSubject(String googleSubject) {
        this.googleSubject = googleSubject;
    }

    public Instant getLastLoginAt() {
        return lastLoginAt;
    }

    public void setLastLoginAt(Instant lastLoginAt) {
        this.lastLoginAt = lastLoginAt;
    }
}
