package com.bridgelabz.labone.service.impl;

import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.dto.request.TimesheetDayRequest;
import com.bridgelabz.labone.dto.response.TimesheetDayResponse;
import com.bridgelabz.labone.entity.AppUser;
import com.bridgelabz.labone.entity.TimesheetDay;
import com.bridgelabz.labone.entity.TimesheetStatus;
import com.bridgelabz.labone.repository.AppUserRepository;
import com.bridgelabz.labone.repository.TimesheetDayRepository;
import com.bridgelabz.labone.service.TimesheetDayService;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import java.time.LocalDate;
import java.util.List;

@Service
public class TimesheetDayServiceImpl implements TimesheetDayService {

    private final TimesheetDayRepository timesheetDayRepository;
    private final AppUserRepository appUserRepository;

    public TimesheetDayServiceImpl(
            TimesheetDayRepository timesheetDayRepository,
            AppUserRepository appUserRepository) {

        this.timesheetDayRepository = timesheetDayRepository;
        this.appUserRepository = appUserRepository;
    }

    // Create Timesheet Day
    @Override
    public TimesheetDayResponse createTimesheetDay(
            TimesheetDayRequest request) {

        validateWorkDate(request.getWorkDate());

        if (request.getTotalMinutes() != null
                && request.getTotalMinutes() < 0) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Total minutes cannot be negative");
        }

        AppUser user = appUserRepository.findById(request.getUserId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "User not found"));

        if (timesheetDayRepository.existsByUser_IdAndWorkDate(
                request.getUserId(), request.getWorkDate())) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Timesheet already exists for this user and work date");
        }

        TimesheetDay timesheetDay = new TimesheetDay();

        timesheetDay.setUser(user);
        timesheetDay.setWorkDate(request.getWorkDate());

        timesheetDay.setStatus(
                request.getStatus() != null
                        ? request.getStatus()
                        : TimesheetStatus.DRAFT
        );

        timesheetDay.setTotalMinutes(
                request.getTotalMinutes() != null
                        ? request.getTotalMinutes()
                        : 0
        );

        timesheetDay.setBlockers(request.getBlockers());
        timesheetDay.setNextPlan(request.getNextPlan());
        timesheetDay.setSummary(request.getSummary());

        TimesheetDay savedTimesheet =
                timesheetDayRepository.save(timesheetDay);

        return convertToResponse(savedTimesheet);
    }

    // Get Timesheet Day By ID
    @Override
    public TimesheetDayResponse getTimesheetDayById(String id) {

        TimesheetDay timesheetDay =
                timesheetDayRepository.findById(id)
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Timesheet not found"));

        return convertToResponse(timesheetDay);
    }

    // Get All Timesheet Days
    @Override
    public List<TimesheetDayResponse> getAllTimesheetDays() {

        return timesheetDayRepository.findAll()
                .stream()
                .map(this::convertToResponse)
                .toList();
    }

    // Get Timesheet Days By User ID
    @Override
    public List<TimesheetDayResponse> getTimesheetDaysByUserId(
            String userId) {

        if (!appUserRepository.existsById(userId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "User not found");
        }

        return timesheetDayRepository
                .findByUser_IdOrderByWorkDateDesc(userId)
                .stream()
                .map(this::convertToResponse)
                .toList();
    }

    // Update Timesheet Day
    @Override
    public TimesheetDayResponse updateTimesheetDay(
            String id, TimesheetDayRequest request) {

        TimesheetDay timesheetDay =
                timesheetDayRepository.findById(id)
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Timesheet not found"));

        validateWorkDate(request.getWorkDate());

        if (request.getTotalMinutes() != null
                && request.getTotalMinutes() < 0) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Total minutes cannot be negative");
        }

        AppUser user = appUserRepository.findById(request.getUserId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "User not found"));

        if (timesheetDayRepository.existsByUser_IdAndWorkDateAndIdNot(
                request.getUserId(),
                request.getWorkDate(),
                id)) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Timesheet already exists for this user and work date");
        }

        timesheetDay.setUser(user);
        timesheetDay.setWorkDate(request.getWorkDate());

        if (request.getStatus() != null) {
            timesheetDay.setStatus(request.getStatus());
        }

        if (request.getTotalMinutes() != null) {
            timesheetDay.setTotalMinutes(request.getTotalMinutes());
        }

        timesheetDay.setBlockers(request.getBlockers());
        timesheetDay.setNextPlan(request.getNextPlan());
        timesheetDay.setSummary(request.getSummary());

        TimesheetDay updatedTimesheet =
                timesheetDayRepository.save(timesheetDay);

        return convertToResponse(updatedTimesheet);
    }

    // Delete Timesheet Day
    @Override
    @Transactional
    public void deleteTimesheetDay(String id) {

        TimesheetDay timesheetDay =
                timesheetDayRepository.findById(id)
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Timesheet not found"));

        timesheetDayRepository.delete(timesheetDay);
    }

    // Validate Work Date Using IST
    private void validateWorkDate(LocalDate workDate) {

        if (workDate == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Work date is required");
        }

        LocalDate today = LocalDate.now(AppConstants.ZONE_IST);

        if (workDate.isAfter(today)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Future work dates are not allowed");
        }
    }

    // Convert Entity To Response DTO
    private TimesheetDayResponse convertToResponse(
            TimesheetDay timesheetDay) {

        return new TimesheetDayResponse(
                timesheetDay.getId(),
                timesheetDay.getUser().getId(),
                timesheetDay.getWorkDate(),
                timesheetDay.getStatus(),
                timesheetDay.getTotalMinutes(),
                timesheetDay.getBlockers(),
                timesheetDay.getNextPlan(),
                timesheetDay.getSummary()
        );
    }
}