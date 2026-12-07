package com.bridgelabz.labone.entity;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(
        name = "project",
        indexes = {
                @Index(name = "idx_project_coe_lab", columnList = "coe_lab_id"),
                @Index(name = "idx_project_lead", columnList = "lead_id"),
                @Index(name = "idx_project_status", columnList = "status")
        }
)
public class Project {

    @Id
    @Column(name = "id", length = 36, nullable = false)
    private String id;

    @Column(name = "name", length = 180, nullable = false, unique = true)
    private String name;

    @Column(name = "type", length = 20, nullable = false)
    private String type = "INTERNAL";

    @Column(name = "coe_lab_id", length = 36)
    private String coeLabId;

    @Column(name = "lead_id", length = 36, nullable = false)
    private String leadId;

    @Column(name = "status", length = 20, nullable = false)
    private String status = "PLANNING";

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    public Project() {
        this.id = UUID.randomUUID().toString();
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getCoeLabId() {
        return coeLabId;
    }

    public void setCoeLabId(String coeLabId) {
        this.coeLabId = coeLabId;
    }

    public String getLeadId() {
        return leadId;
    }

    public void setLeadId(String leadId) {
        this.leadId = leadId;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public void setStartDate(LocalDate startDate) {
        this.startDate = startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public void setEndDate(LocalDate endDate) {
        this.endDate = endDate;
    }
}