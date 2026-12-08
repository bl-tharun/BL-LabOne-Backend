package com.bridgelabz.labone.service.impl;

import com.bridgelabz.labone.dto.request.TimesheetEntryRequest;
import com.bridgelabz.labone.dto.response.TimesheetEntryResponse;
import com.bridgelabz.labone.entity.TimesheetDay;
import com.bridgelabz.labone.entity.TimesheetEntry;
import com.bridgelabz.labone.entity.TimesheetStatus;
import com.bridgelabz.labone.repository.TimesheetDayRepository;
import com.bridgelabz.labone.repository.TimesheetEntryRepository;
import com.bridgelabz.labone.service.TimesheetEntryService;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class TimesheetEntryServiceImpl implements TimesheetEntryService {

    private final TimesheetEntryRepository timesheetEntryRepository;
    private final TimesheetDayRepository timesheetDayRepository;

    public TimesheetEntryServiceImpl(
            TimesheetEntryRepository timesheetEntryRepository,
            TimesheetDayRepository timesheetDayRepository) {

        this.timesheetEntryRepository = timesheetEntryRepository;
        this.timesheetDayRepository = timesheetDayRepository;
    }

    // Create Timesheet Entry
    @Override
    @Transactional
    public TimesheetEntryResponse createTimesheetEntry(
            TimesheetEntryRequest request) {

        TimesheetDay timesheetDay = getTimesheetDay(
                request.getTimesheetDayId());

        validateEditableStatus(timesheetDay);

        validateTotalMinutes(
                timesheetDay.getId(),
                request.getMinutes(),
                null
        );

        TimesheetEntry entry = new TimesheetEntry();

        entry.setTimesheetDay(timesheetDay);
        entry.setUser(timesheetDay.getUser());
        entry.setWorkDate(timesheetDay.getWorkDate());

        entry.setActivityType(request.getActivityType());
        entry.setProjectId(request.getProjectId());
        entry.setTaskId(request.getTaskId());
        entry.setMinutes(request.getMinutes());

        TimesheetEntry savedEntry =
                timesheetEntryRepository.save(entry);

        updateTotalMinutes(timesheetDay);

        return convertToResponse(savedEntry);
    }

    // Get Timesheet Entry By ID
    @Override
    @Transactional(readOnly = true)
    public TimesheetEntryResponse getTimesheetEntryById(String id) {

        TimesheetEntry entry =
                timesheetEntryRepository.findById(id)
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Timesheet entry not found"));

        return convertToResponse(entry);
    }

    // Get All Timesheet Entries
    @Override
    @Transactional(readOnly = true)
    public List<TimesheetEntryResponse> getAllTimesheetEntries() {

        return timesheetEntryRepository.findAll()
                .stream()
                .map(this::convertToResponse)
                .toList();
    }

    // Get Entries By Timesheet Day ID
    @Override
    @Transactional(readOnly = true)
    public List<TimesheetEntryResponse> getEntriesByTimesheetDayId(
            String timesheetDayId) {

        if (!timesheetDayRepository.existsById(timesheetDayId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Timesheet day not found");
        }

        return timesheetEntryRepository
                .findByTimesheetDay_Id(timesheetDayId)
                .stream()
                .map(this::convertToResponse)
                .toList();
    }

    // Get Entries By User ID
    @Override
    @Transactional(readOnly = true)
    public List<TimesheetEntryResponse> getEntriesByUserId(
            String userId) {

        return timesheetEntryRepository
                .findByUser_Id(userId)
                .stream()
                .map(this::convertToResponse)
                .toList();
    }

    // Update Timesheet Entry
    @Override
    @Transactional
    public TimesheetEntryResponse updateTimesheetEntry(
            String id,
            TimesheetEntryRequest request) {

        TimesheetEntry entry =
                timesheetEntryRepository.findById(id)
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Timesheet entry not found"));

        TimesheetDay oldDay = entry.getTimesheetDay();

        TimesheetDay newDay = getTimesheetDay(
                request.getTimesheetDayId());

        validateEditableStatus(oldDay);
        validateEditableStatus(newDay);

        validateTotalMinutes(
                newDay.getId(),
                request.getMinutes(),
                oldDay.getId().equals(newDay.getId())
                        ? id : null
        );

        entry.setTimesheetDay(newDay);
        entry.setUser(newDay.getUser());
        entry.setWorkDate(newDay.getWorkDate());

        entry.setActivityType(request.getActivityType());
        entry.setProjectId(request.getProjectId());
        entry.setTaskId(request.getTaskId());
        entry.setMinutes(request.getMinutes());

        TimesheetEntry updatedEntry =
                timesheetEntryRepository.save(entry);

        updateTotalMinutes(oldDay);

        if (!oldDay.getId().equals(newDay.getId())) {
            updateTotalMinutes(newDay);
        }

        return convertToResponse(updatedEntry);
    }

    // Delete Timesheet Entry
    @Override
    @Transactional
    public void deleteTimesheetEntry(String id) {

        TimesheetEntry entry =
                timesheetEntryRepository.findById(id)
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Timesheet entry not found"));

        TimesheetDay timesheetDay = entry.getTimesheetDay();

        validateEditableStatus(timesheetDay);

        timesheetEntryRepository.delete(entry);

        updateTotalMinutes(timesheetDay);
    }

    // Get Timesheet Day
    private TimesheetDay getTimesheetDay(String timesheetDayId) {

        return timesheetDayRepository.findById(timesheetDayId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Timesheet day not found"));
    }

    // Validate Timesheet Status
    private void validateEditableStatus(TimesheetDay timesheetDay) {

        if (timesheetDay.getStatus() != TimesheetStatus.DRAFT
                && timesheetDay.getStatus() != TimesheetStatus.RETURNED) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Entries can only be modified when timesheet status is DRAFT or RETURNED");
        }
    }

    // Validate Maximum Daily Minutes
    private void validateTotalMinutes(
            String timesheetDayId,
            Short newMinutes,
            String excludedEntryId) {

        Long existingMinutes =
                timesheetEntryRepository
                        .getTotalMinutesByTimesheetDayId(timesheetDayId);

        if (excludedEntryId != null) {

            TimesheetEntry existingEntry =
                    timesheetEntryRepository.findById(excludedEntryId)
                            .orElseThrow(() -> new ResponseStatusException(
                                    HttpStatus.NOT_FOUND,
                                    "Timesheet entry not found"));

            existingMinutes -= existingEntry.getMinutes();
        }

        long totalMinutes = existingMinutes + newMinutes;

        if (totalMinutes > 960) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Daily working time cannot exceed 960 minutes");
        }
    }

    // Update Timesheet Day Total Minutes
    private void updateTotalMinutes(TimesheetDay timesheetDay) {

        Long totalMinutes =
                timesheetEntryRepository
                        .getTotalMinutesByTimesheetDayId(
                                timesheetDay.getId());

        timesheetDay.setTotalMinutes(totalMinutes.intValue());

        timesheetDayRepository.save(timesheetDay);
    }

    // Convert Entity To Response DTO
    private TimesheetEntryResponse convertToResponse(
            TimesheetEntry entry) {

        return new TimesheetEntryResponse(
                entry.getId(),
                entry.getTimesheetDay().getId(),
                entry.getUser().getId(),
                entry.getWorkDate(),
                entry.getActivityType(),
                entry.getProjectId(),
                entry.getTaskId(),
                entry.getMinutes()
        );
    }
}