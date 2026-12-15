package com.bridgelabz.labone.dto.request;

import jakarta.validation.constraints.Size;

/**
 * Optional blockers and next-day plan submitted when locking a timesheet day (TS-05).
 */
public class TimesheetSubmitRequest {

    @Size(max = 2000, message = "Blockers must not exceed 2000 characters")
    private String blockers;

    @Size(max = 2000, message = "Next plan must not exceed 2000 characters")
    private String nextPlan;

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
}
