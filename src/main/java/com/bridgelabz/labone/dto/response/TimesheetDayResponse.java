package com.bridgelabz.labone.dto.response;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record TimesheetDayResponse(
        String id,
        String userId,
        LocalDate workDate,
        String status,
        int totalMinutes,
        boolean belowTargetFlag,
        boolean overTenHoursFlag,
        String blockers,
        String nextPlan,
        String summary,
        Instant submittedAt,
        String reviewerId,
        Instant reviewedAt,
        String reviewNote,
        List<TimesheetEntryResponse> entries
) {
}
