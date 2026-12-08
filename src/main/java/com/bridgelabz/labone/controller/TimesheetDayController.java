
package com.bridgelabz.labone.controller;

import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.dto.request.TimesheetDayRequest;
import com.bridgelabz.labone.dto.response.TimesheetDayResponse;
import com.bridgelabz.labone.service.TimesheetDayService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping(AppConstants.TIMESHEET_DAY_API)
public class TimesheetDayController {

    private final TimesheetDayService timesheetDayService;

    public TimesheetDayController(
            TimesheetDayService timesheetDayService) {

        this.timesheetDayService = timesheetDayService;
    }

    // Create Timesheet Day
    @PostMapping
    public ResponseEntity<TimesheetDayResponse> createTimesheetDay(
            @Valid @RequestBody TimesheetDayRequest request) {

        TimesheetDayResponse response =
                timesheetDayService.createTimesheetDay(request);

        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    // Get Timesheet Day By ID
    @GetMapping("/{id}")
    public ResponseEntity<TimesheetDayResponse> getTimesheetDayById(
            @PathVariable String id) {

        TimesheetDayResponse response =
                timesheetDayService.getTimesheetDayById(id);

        return ResponseEntity.ok(response);
    }

    // Get All Timesheet Days
    @GetMapping
    public ResponseEntity<List<TimesheetDayResponse>> getAllTimesheetDays() {

        List<TimesheetDayResponse> response =
                timesheetDayService.getAllTimesheetDays();

        return ResponseEntity.ok(response);
    }

    // Get Timesheet Days By User ID
    @GetMapping("/user/{userId}")
    public ResponseEntity<List<TimesheetDayResponse>> getTimesheetDaysByUserId(
            @PathVariable String userId) {

        List<TimesheetDayResponse> response =
                timesheetDayService.getTimesheetDaysByUserId(userId);

        return ResponseEntity.ok(response);
    }

    // Update Timesheet Day
    @PutMapping("/{id}")
    public ResponseEntity<TimesheetDayResponse> updateTimesheetDay(
            @PathVariable String id,
            @Valid @RequestBody TimesheetDayRequest request) {

        TimesheetDayResponse response =
                timesheetDayService.updateTimesheetDay(id, request);

        return ResponseEntity.ok(response);
    }

    // Delete Timesheet Day
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteTimesheetDay(
            @PathVariable String id) {

        timesheetDayService.deleteTimesheetDay(id);

        return ResponseEntity.noContent().build();
    }
}
