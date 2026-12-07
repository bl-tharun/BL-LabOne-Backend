package com.bridgelabz.labone.repository;

import com.bridgelabz.labone.entity.TimesheetEntry;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TimesheetEntryRepository
        extends JpaRepository<TimesheetEntry, String> {

    List<TimesheetEntry> findByTimesheetDay_Id(String timesheetDayId);

    List<TimesheetEntry> findByUser_Id(String userId);

    @Query("""
            SELECT COALESCE(SUM(entry.minutes), 0)
            FROM TimesheetEntry entry
            WHERE entry.timesheetDay.id = :timesheetDayId
            """)
    Long getTotalMinutesByTimesheetDayId(
            @Param("timesheetDayId") String timesheetDayId);

}