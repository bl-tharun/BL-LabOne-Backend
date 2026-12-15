package com.bridgelabz.labone.dto.response;

import java.time.LocalDate;
import java.util.List;

public record TimesheetWeekResponse(
        LocalDate weekStart,
        LocalDate weekEnd,
        int dailyTargetMinutes,
        int totalWeekMinutes,
        List<TimesheetDayResponse> days
) {
}
