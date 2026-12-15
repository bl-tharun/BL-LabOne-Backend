package com.bridgelabz.labone.service;

import com.bridgelabz.labone.dto.request.TimesheetEntryRequest;
import com.bridgelabz.labone.dto.request.TimesheetSubmitRequest;
import com.bridgelabz.labone.dto.response.TimesheetDayResponse;
import com.bridgelabz.labone.dto.response.TimesheetEntryResponse;
import com.bridgelabz.labone.dto.response.TimesheetWeekResponse;

import java.time.LocalDate;

public interface TimesheetService {

    TimesheetWeekResponse getMyWeek(LocalDate week);

    TimesheetEntryResponse addEntry(LocalDate date, TimesheetEntryRequest request);

    TimesheetEntryResponse updateEntry(String entryId, TimesheetEntryRequest request);

    void deleteEntry(String entryId);

    TimesheetDayResponse submitDay(LocalDate date, TimesheetSubmitRequest request);
}
