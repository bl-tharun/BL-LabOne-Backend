package com.bridgelabz.labone.dashboard.laboverview;

import java.time.LocalDate;

/**
 * Service boundary for the CoE Lab Head ({@code lab-overview}) dashboard.
 */
public interface CoeHeadDashboardService {

    CoeHeadDashboardResponse getDashboard(LocalDate date, String coeLabId);
}
