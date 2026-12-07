package com.bridgelabz.labone.dto.response;

import com.bridgelabz.labone.entity.TimesheetStatus;

import java.time.LocalDate;

public class TimesheetDayResponse {

    private String id;
    private String userId;
    private LocalDate workDate;
    private TimesheetStatus status;
    private Integer totalMinutes;
    private String blockers;
    private String nextPlan;
    private String summary;

    public TimesheetDayResponse() {
    }

    public TimesheetDayResponse(
            String id,
            String userId,
            LocalDate workDate,
            TimesheetStatus status,
            Integer totalMinutes,
            String blockers,
            String nextPlan,
            String summary) {

        this.id = id;
        this.userId = userId;
        this.workDate = workDate;
        this.status = status;
        this.totalMinutes = totalMinutes;
        this.blockers = blockers;
        this.nextPlan = nextPlan;
        this.summary = summary;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public LocalDate getWorkDate() {
        return workDate;
    }

    public void setWorkDate(LocalDate workDate) {
        this.workDate = workDate;
    }

    public TimesheetStatus getStatus() {
        return status;
    }

    public void setStatus(TimesheetStatus status) {
        this.status = status;
    }

    public Integer getTotalMinutes() {
        return totalMinutes;
    }

    public void setTotalMinutes(Integer totalMinutes) {
        this.totalMinutes = totalMinutes;
    }

    public String getBlockers() {
        return blockers;
    }

    public void setBlockers(String blockers) {
        this.blockers = blockers;
    }

    public String getNextPlan() {
        return nextPlan;
    }

    public void setNextPlan(String nextPlan) {
        this.nextPlan = nextPlan;
    }

    public String getSummary() {
        return summary;
    }

    public void setSummary(String summary) {
        this.summary = summary;
    }
}