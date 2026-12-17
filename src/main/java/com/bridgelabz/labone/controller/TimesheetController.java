package com.bridgelabz.labone.controller;

import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.dto.request.TimesheetEntryRequest;
import com.bridgelabz.labone.dto.request.TimesheetSubmitRequest;
import com.bridgelabz.labone.dto.response.TimesheetDayResponse;
import com.bridgelabz.labone.dto.response.TimesheetEntryResponse;
import com.bridgelabz.labone.dto.response.TimesheetWeekResponse;
import com.bridgelabz.labone.service.TimesheetService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/**
 * Self-service Timesheet Days & Entries endpoints (TS-02, TS-03, TS-05, TS-08).
 */
@Tag(name = "Timesheets", description = "Self-service timesheet week, entries, and day submission")
@RestController
@RequestMapping(AppConstants.API)
public class TimesheetController {

    private final TimesheetService timesheetService;

    public TimesheetController(TimesheetService timesheetService) {
        this.timesheetService = timesheetService;
    }

    @Operation(summary = "Get the caller's Monday-Saturday timesheet week")
    @GetMapping("/timesheets/me")
    public TimesheetWeekResponse getMyWeek(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate week) {
        return timesheetService.getMyWeek(week);
    }

    @Operation(summary = "Add a timesheet entry to a Draft or Returned day")
    @PostMapping("/timesheets/me/{date}/entries")
    @ResponseStatus(HttpStatus.CREATED)
    public TimesheetEntryResponse addEntry(
            @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @Valid @RequestBody TimesheetEntryRequest request) {
        return timesheetService.addEntry(date, request);
    }

    @Operation(summary = "Update a timesheet entry on a Draft or Returned day")
    @PutMapping("/timesheet-entries/{id}")
    public TimesheetEntryResponse updateEntry(
            @PathVariable String id,
            @Valid @RequestBody TimesheetEntryRequest request) {
        return timesheetService.updateEntry(id, request);
    }

    @Operation(summary = "Delete a timesheet entry from a Draft or Returned day")
    @DeleteMapping("/timesheet-entries/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteEntry(@PathVariable String id) {
        timesheetService.deleteEntry(id);
    }

    @Operation(summary = "Submit and lock a timesheet day")
    @PostMapping("/timesheets/me/{date}/submit")
    public TimesheetDayResponse submitDay(
            @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @Valid @RequestBody(required = false) TimesheetSubmitRequest request) {
        return timesheetService.submitDay(date, request);
    }
}
