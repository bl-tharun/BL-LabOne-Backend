package com.bridgelabz.labone.util;

import com.bridgelabz.labone.constant.AppConstants;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class WorkingDaysTest {

    // 2026-11-28 is a Saturday
    @ParameterizedTest
    @CsvSource({
            "2026-12-01T10:00, 2026-11-30",
            "2026-12-01T19:29, 2026-11-30",
            "2026-12-01T19:30, 2026-12-01",
            "2026-11-28T10:00, 2026-11-27",
            "2026-11-28T20:00, 2026-11-28",
            "2026-11-29T10:00, 2026-11-28",
            "2026-11-29T21:00, 2026-11-28",
            "2026-11-30T10:00, 2026-11-28",
    })
    void lastPastCutoffSkipsSundaysAndDaysStillOpen(LocalDateTime nowIst, LocalDate expected) {
        assertThat(WorkingDays.lastPastCutoff(nowIst.atZone(AppConstants.ZONE_IST))).isEqualTo(expected);
    }
}
