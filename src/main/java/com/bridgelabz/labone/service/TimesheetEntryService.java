package com.bridgelabz.labone.service;

import com.bridgelabz.labone.dto.request.TimesheetEntryRequest;
import com.bridgelabz.labone.dto.response.TimesheetEntryResponse;

import java.util.List;

public interface TimesheetEntryService {

    TimesheetEntryResponse createTimesheetEntry(
            TimesheetEntryRequest request);

    TimesheetEntryResponse getTimesheetEntryById(String id);

    List<TimesheetEntryResponse> getAllTimesheetEntries();

    List<TimesheetEntryResponse> getEntriesByTimesheetDayId(
            String timesheetDayId);

    List<TimesheetEntryResponse> getEntriesByUserId(String userId);

    TimesheetEntryResponse updateTimesheetEntry(
            String id, TimesheetEntryRequest request);

    void deleteTimesheetEntry(String id);
}