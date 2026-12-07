package com.bridgelabz.labone.controller;

import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.dto.request.TimesheetEntryRequest;
import com.bridgelabz.labone.dto.response.TimesheetEntryResponse;
import com.bridgelabz.labone.response.APIResponse;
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
    public ResponseEntity<APIResponse<TimesheetEntryResponse>>
    createTimesheetEntry(
            @Valid @RequestBody TimesheetEntryRequest request) {

        TimesheetEntryResponse response =
                timesheetEntryService.createTimesheetEntry(request);

        APIResponse<TimesheetEntryResponse> apiResponse =
                APIResponse.created(
                        "Timesheet entry created successfully",
                        response
                );

        return new ResponseEntity<>(apiResponse, HttpStatus.CREATED);
    }

    // Get Timesheet Entry By ID
    @GetMapping("/{id}")
    public ResponseEntity<APIResponse<TimesheetEntryResponse>>
    getTimesheetEntryById(@PathVariable String id) {

        TimesheetEntryResponse response =
                timesheetEntryService.getTimesheetEntryById(id);

        APIResponse<TimesheetEntryResponse> apiResponse =
                APIResponse.ok(
                        "Timesheet entry retrieved successfully",
                        response
                );

        return ResponseEntity.ok(apiResponse);
    }

    // Get All Timesheet Entries
    @GetMapping
    public ResponseEntity<APIResponse<List<TimesheetEntryResponse>>>
    getAllTimesheetEntries() {

        List<TimesheetEntryResponse> response =
                timesheetEntryService.getAllTimesheetEntries();

        APIResponse<List<TimesheetEntryResponse>> apiResponse =
                APIResponse.ok(
                        "Timesheet entries retrieved successfully",
                        response
                );

        return ResponseEntity.ok(apiResponse);
    }

    // Get Entries By Timesheet Day ID
    @GetMapping("/timesheet-day/{timesheetDayId}")
    public ResponseEntity<APIResponse<List<TimesheetEntryResponse>>>
    getEntriesByTimesheetDayId(
            @PathVariable String timesheetDayId) {

        List<TimesheetEntryResponse> response =
                timesheetEntryService.getEntriesByTimesheetDayId(
                        timesheetDayId);

        APIResponse<List<TimesheetEntryResponse>> apiResponse =
                APIResponse.ok(
                        "Timesheet entries retrieved successfully",
                        response
                );

        return ResponseEntity.ok(apiResponse);
    }

    // Get Entries By User ID
    @GetMapping("/user/{userId}")
    public ResponseEntity<APIResponse<List<TimesheetEntryResponse>>>
    getEntriesByUserId(@PathVariable String userId) {

        List<TimesheetEntryResponse> response =
                timesheetEntryService.getEntriesByUserId(userId);

        APIResponse<List<TimesheetEntryResponse>> apiResponse =
                APIResponse.ok(
                        "User timesheet entries retrieved successfully",
                        response
                );

        return ResponseEntity.ok(apiResponse);
    }

    // Update Timesheet Entry
    @PutMapping("/{id}")
    public ResponseEntity<APIResponse<TimesheetEntryResponse>>
    updateTimesheetEntry(
            @PathVariable String id,
            @Valid @RequestBody TimesheetEntryRequest request) {

        TimesheetEntryResponse response =
                timesheetEntryService.updateTimesheetEntry(id, request);

        APIResponse<TimesheetEntryResponse> apiResponse =
                APIResponse.ok(
                        "Timesheet entry updated successfully",
                        response
                );

        return ResponseEntity.ok(apiResponse);
    }

    // Delete Timesheet Entry
    @DeleteMapping("/{id}")
    public ResponseEntity<APIResponse<Void>>
    deleteTimesheetEntry(@PathVariable String id) {

        timesheetEntryService.deleteTimesheetEntry(id);

        APIResponse<Void> apiResponse =
                APIResponse.success(
                        HttpStatus.OK.value(),
                        "Timesheet entry deleted successfully"
                );

        return ResponseEntity.ok(apiResponse);
    }
}