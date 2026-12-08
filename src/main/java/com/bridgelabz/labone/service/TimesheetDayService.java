package com.bridgelabz.labone.service;

import com.bridgelabz.labone.dto.request.TimesheetDayRequest;
import com.bridgelabz.labone.dto.response.TimesheetDayResponse;

import java.util.List;

public interface TimesheetDayService {

    TimesheetDayResponse createTimesheetDay(TimesheetDayRequest request);

    TimesheetDayResponse getTimesheetDayById(String id);

    List<TimesheetDayResponse> getAllTimesheetDays();

    List<TimesheetDayResponse> getTimesheetDaysByUserId(String userId);

    TimesheetDayResponse updateTimesheetDay(
            String id, TimesheetDayRequest request);

    void deleteTimesheetDay(String id);

}