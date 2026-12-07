package com.bridgelabz.labone.controller;

import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.dto.request.TimesheetDayRequest;
import com.bridgelabz.labone.dto.response.TimesheetDayResponse;
import com.bridgelabz.labone.response.APIResponse;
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
    public ResponseEntity<APIResponse<TimesheetDayResponse>>
    createTimesheetDay(
            @Valid @RequestBody TimesheetDayRequest request) {

        TimesheetDayResponse response =
                timesheetDayService.createTimesheetDay(request);

        APIResponse<TimesheetDayResponse> apiResponse =
                APIResponse.created(
                        "Timesheet created successfully",
                        response
                );

        return new ResponseEntity<>(apiResponse, HttpStatus.CREATED);
    }

    // Get Timesheet Day By ID
    @GetMapping("/{id}")
    public ResponseEntity<APIResponse<TimesheetDayResponse>>
    getTimesheetDayById(@PathVariable String id) {

        TimesheetDayResponse response =
                timesheetDayService.getTimesheetDayById(id);

        APIResponse<TimesheetDayResponse> apiResponse =
                APIResponse.ok(
                        "Timesheet retrieved successfully",
                        response
                );

        return ResponseEntity.ok(apiResponse);
    }

    // Get All Timesheet Days
    @GetMapping
    public ResponseEntity<APIResponse<List<TimesheetDayResponse>>>
    getAllTimesheetDays() {

        List<TimesheetDayResponse> response =
                timesheetDayService.getAllTimesheetDays();

        APIResponse<List<TimesheetDayResponse>> apiResponse =
                APIResponse.ok(
                        "Timesheets retrieved successfully",
                        response
                );

        return ResponseEntity.ok(apiResponse);
    }

    // Get Timesheet Days By User ID
    @GetMapping("/user/{userId}")
    public ResponseEntity<APIResponse<List<TimesheetDayResponse>>>
    getTimesheetDaysByUserId(@PathVariable String userId) {

        List<TimesheetDayResponse> response =
                timesheetDayService.getTimesheetDaysByUserId(userId);

        APIResponse<List<TimesheetDayResponse>> apiResponse =
                APIResponse.ok(
                        "User timesheets retrieved successfully",
                        response
                );

        return ResponseEntity.ok(apiResponse);
    }

    // Update Timesheet Day
    @PutMapping("/{id}")
    public ResponseEntity<APIResponse<TimesheetDayResponse>>
    updateTimesheetDay(
            @PathVariable String id,
            @Valid @RequestBody TimesheetDayRequest request) {

        TimesheetDayResponse response =
                timesheetDayService.updateTimesheetDay(id, request);

        APIResponse<TimesheetDayResponse> apiResponse =
                APIResponse.ok(
                        "Timesheet updated successfully",
                        response
                );

        return ResponseEntity.ok(apiResponse);
    }

    // Delete Timesheet Day
    @DeleteMapping("/{id}")
    public ResponseEntity<APIResponse<Void>>
    deleteTimesheetDay(@PathVariable String id) {

        timesheetDayService.deleteTimesheetDay(id);

        APIResponse<Void> apiResponse =
                APIResponse.success(
                        HttpStatus.OK.value(),
                        "Timesheet deleted successfully"
                );

        return ResponseEntity.ok(apiResponse);
    }
}