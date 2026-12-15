package com.bridgelabz.labone.repository;

import com.bridgelabz.labone.entity.TimesheetEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface TimesheetEntryRepository extends JpaRepository<TimesheetEntry, String> {

    List<TimesheetEntry> findByTimesheetDayIdOrderByCreatedAtAsc(String timesheetDayId);

    List<TimesheetEntry> findByTimesheetDayIdInOrderByWorkDateAscCreatedAtAsc(Collection<String> timesheetDayIds);

    @Query("SELECT COALESCE(SUM(e.minutes), 0L) FROM TimesheetEntry e WHERE e.timesheetDayId = :dayId")
    long sumMinutesByTimesheetDayId(@Param("dayId") String dayId);
}
