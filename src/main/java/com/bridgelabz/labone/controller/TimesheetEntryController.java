
package com.bridgelabz.labone.controller;

import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.dto.request.TimesheetEntryRequest;
import com.bridgelabz.labone.dto.response.TimesheetEntryResponse;
import com.bridgelabz.labone.service.TimesheetEntryService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping(AppConstants.TIMESHEET_ENTRY_API)
public class TimesheetEntryController {

    private final TimesheetEntryService timesheetEntryService;

    public TimesheetEntryController(
            TimesheetEntryService timesheetEntryService) {

        this.timesheetEntryService = timesheetEntryService;
    }

    // Create Timesheet Entry
    @PostMapping
    public ResponseEntity<TimesheetEntryResponse> createTimesheetEntry(
            @Valid @RequestBody TimesheetEntryRequest request) {

        TimesheetEntryResponse response =
                timesheetEntryService.createTimesheetEntry(request);

        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    // Get Timesheet Entry By ID
    @GetMapping("/{id}")
    public ResponseEntity<TimesheetEntryResponse> getTimesheetEntryById(
            @PathVariable String id) {

        TimesheetEntryResponse response =
                timesheetEntryService.getTimesheetEntryById(id);

        return ResponseEntity.ok(response);
    }

    // Get All Timesheet Entries
    @GetMapping
    public ResponseEntity<List<TimesheetEntryResponse>> getAllTimesheetEntries() {

        List<TimesheetEntryResponse> response =
                timesheetEntryService.getAllTimesheetEntries();

        return ResponseEntity.ok(response);
    }

    // Get Entries By Timesheet Day ID
    @GetMapping("/timesheet-day/{timesheetDayId}")
    public ResponseEntity<List<TimesheetEntryResponse>> getEntriesByTimesheetDayId(
            @PathVariable String timesheetDayId) {

        List<TimesheetEntryResponse> response =
                timesheetEntryService.getEntriesByTimesheetDayId(
                        timesheetDayId);

        return ResponseEntity.ok(response);
    }

    // Get Entries By User ID
    @GetMapping("/user/{userId}")
    public ResponseEntity<List<TimesheetEntryResponse>> getEntriesByUserId(
            @PathVariable String userId) {

        List<TimesheetEntryResponse> response =
                timesheetEntryService.getEntriesByUserId(userId);

        return ResponseEntity.ok(response);
    }

    // Update Timesheet Entry
    @PutMapping("/{id}")
    public ResponseEntity<TimesheetEntryResponse> updateTimesheetEntry(
            @PathVariable String id,
            @Valid @RequestBody TimesheetEntryRequest request) {

        TimesheetEntryResponse response =
                timesheetEntryService.updateTimesheetEntry(id, request);

        return ResponseEntity.ok(response);
    }

    // Delete Timesheet Entry
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteTimesheetEntry(
            @PathVariable String id) {

        timesheetEntryService.deleteTimesheetEntry(id);

        return ResponseEntity.noContent().build();
    }
}
