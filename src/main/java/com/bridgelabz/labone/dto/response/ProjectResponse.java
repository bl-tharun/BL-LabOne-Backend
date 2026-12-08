package com.bridgelabz.labone.dto.response;

import java.time.LocalDate;

public class ProjectResponse {

    private String id;
    private String name;
    private String type;
    private String coeLabId;
    private String leadId;
    private String status;
    private LocalDate startDate;
    private LocalDate endDate;

    public ProjectResponse() {
    }

    public ProjectResponse(
            String id,
            String name,
            String type,
            String coeLabId,
            String leadId,
            String status,
            LocalDate startDate,
            LocalDate endDate
    ) {
        this.id = id;
        this.name = name;
        this.type = type;
        this.coeLabId = coeLabId;
        this.leadId = leadId;
        this.status = status;
        this.startDate = startDate;
        this.endDate = endDate;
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