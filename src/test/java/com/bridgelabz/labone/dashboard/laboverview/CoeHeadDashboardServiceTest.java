package com.bridgelabz.labone.dashboard.laboverview;

import com.bridgelabz.labone.dashboard.laboverview.CoeHeadDashboardRepository.CoeLabHeader;
import com.bridgelabz.labone.dashboard.laboverview.CoeHeadDashboardRepository.ProjectAllocation;
import com.bridgelabz.labone.dashboard.laboverview.CoeHeadDashboardRepository.ScopedEngineerRow;
import com.bridgelabz.labone.dashboard.laboverview.CoeHeadDashboardRepository.TaskSummary;
import com.bridgelabz.labone.dto.response.ScopeContext;
import com.bridgelabz.labone.exception.BusinessRuleException;
import com.bridgelabz.labone.exception.ResourceNotFoundException;
import com.bridgelabz.labone.service.ScopeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CoeHeadDashboardServiceTest {

    @Mock
    CoeHeadDashboardRepository repository;

    @Mock
    ScopeService scopeService;

    private CoeHeadDashboardServiceImpl service;
    private ScopeContext coeHeadScope;
    private ScopeContext aphScope;
    private ScopeContext ceoScope;

    @BeforeEach
    void setUp() {
        // 2026-11-28T14:30:00Z = Saturday 2026-11-28 20:00 IST, after the 19:30 cut-off
        Clock fixedClock = Clock.fixed(Instant.parse("2026-11-28T14:30:00Z"), ZoneOffset.UTC);
        service = new CoeHeadDashboardServiceImpl(repository, scopeService, fixedClock);

        coeHeadScope = new ScopeContext(
                "coe-head-1", "COE_HEAD", (short) 70, "COE_LAB_AND_REPORTING_LINE",
                Set.of("VIEW_REPORTS", "MANAGE_PEOPLE"), "loc-chn", "coe-srm",
                false, Set.of("coe-head-1", "eng-1", "eng-2", "eng-3"), Set.of(), Set.of());

        aphScope = new ScopeContext(
                "aph-1", "ASST_PRACTICE_HEAD", (short) 40, "COE_LAB_AND_REPORTING_LINE",
                Set.of("VIEW_REPORTS"), "loc-chn", "coe-srm",
                false, Set.of("aph-1", "eng-1"), Set.of(), Set.of());

        ceoScope = new ScopeContext(
                "ceo-1", "CEO", (short) 100, "ORG",
                Set.of("VIEW_REPORTS", "MANAGE_PEOPLE"), null, null,
                true, Set.of(), Set.of(), Set.of());

        lenient().when(scopeService.currentScope()).thenReturn(coeHeadScope);
        lenient().when(scopeService.hasPermission(any(ScopeContext.class), any()))
                .thenAnswer(inv -> {
                    ScopeContext s = inv.getArgument(0);
                    String perm = inv.getArgument(1);
                    return s != null && s.permissions().contains(perm);
                });
    }

    @Test
    void getDashboard_coeHeadHappyPath_computesKpisUtilisationFlagsAndBatchPlaceholders() {
        LocalDate saturday = LocalDate.of(2026, 11, 28);
        when(repository.findCoeLabById("coe-srm")).thenReturn(Optional.of(
                new CoeLabHeader("coe-srm", "SRM-COE", "SRM CoE", "Chennai")));

        List<ScopedEngineerRow> engineers = List.of(
                new ScopedEngineerRow("eng-1", "Asha", "MODULE_LEAD", "Module Lead", "Chennai", 40),
                new ScopedEngineerRow("eng-2", "Bala", "SSE", "Senior Software Engineer", "Chennai", 40),
                new ScopedEngineerRow("eng-3", "Chetan", "SE", "Software Engineer", "Chennai", 40)
        );
        List<String> ids = List.of("eng-1", "eng-2", "eng-3");
        when(repository.findScopedEngineersInCoeLab("coe-srm")).thenReturn(engineers);
        when(repository.findActiveProjectAllocationsByUserIds(ids)).thenReturn(Map.of(
                "eng-1", new ProjectAllocation(48, 3L), // 120% -> OVER_CAPACITY
                "eng-2", new ProjectAllocation(24, 2L), // 60%  -> NORMAL
                "eng-3", new ProjectAllocation(12, 1L)  // 30%  -> UNDER_50
        ));
        when(repository.findOpenTaskCountsByUserIds(ids)).thenReturn(Map.of(
                "eng-1", 5L,
                "eng-2", 3L
        ));
        when(repository.findLabTaskSummary("coe-srm", ids, saturday))
                .thenReturn(new TaskSummary(10L, 2L));
        when(repository.countDailyLogsClosed(ids, saturday)).thenReturn(2L);

        CoeHeadDashboardResponse result = service.getDashboard(null, null);

        assertThat(result.coeLabId()).isEqualTo("coe-srm");
        assertThat(result.coeLabCode()).isEqualTo("SRM-COE");
        assertThat(result.coeLabName()).isEqualTo("SRM CoE");
        assertThat(result.locationName()).isEqualTo("Chennai");
        assertThat(result.date()).isEqualTo(saturday);
        assertThat(result.averageUtilisationPercent()).isEqualTo(70.0); // (120 + 60 + 30) / 3
        assertThat(result.overCapacityCount()).isEqualTo(1L);
        assertThat(result.under50Count()).isEqualTo(1L);
        assertThat(result.openTasksCount()).isEqualTo(10L);
        assertThat(result.overdueTasksCount()).isEqualTo(2L);
        assertThat(result.batchesCount()).isZero();
        assertThat(result.studentsCount()).isZero();
        assertThat(result.batchesNeedingAttentionCount()).isZero();
        assertThat(result.dailyLogsClosedCount()).isEqualTo(2L);
        assertThat(result.dailyLogsTotalEngineers()).isEqualTo(3L);
        assertThat(result.dailyLogsDate()).isEqualTo(saturday);
        assertThat(result.dailyLogsDateLabel()).isEqualTo("Sat 28 Nov");
        assertThat(result.batchDataAvailable()).isFalse();
        assertThat(result.batchDataNote()).contains("planned for a later release");

        assertThat(result.workloadByEngineer()).hasSize(3);
        assertThat(result.workloadByEngineer().get(0).plannedHoursWeek().classesHours()).isZero();
        assertThat(result.workloadByEngineer().get(0).plannedHoursWeek().projectsHours()).isEqualTo(48);
        assertThat(result.workloadByEngineer().get(0).plannedHoursWeek().responsibilitiesHours()).isZero();
        assertThat(result.workloadByEngineer().get(0).plannedHoursWeek().totalPlannedHours()).isEqualTo(48);
        assertThat(result.workloadByEngineer().get(0).plannedHoursWeek().utilisationPercent()).isEqualTo(120);
        assertThat(result.workloadByEngineer().get(0).flag()).isEqualTo("OVER_CAPACITY");
        assertThat(result.workloadByEngineer().get(1).flag()).isEqualTo("NORMAL");
        assertThat(result.workloadByEngineer().get(2).flag()).isEqualTo("UNDER_50");
        assertThat(result.workloadByEngineer().get(2).openTasksCount()).isZero();
    }

    @Test
    void getDashboard_aphFallsBackToHeadUserLabWhenUserCoeLabIdNull() {
        ScopeContext aphWithoutLabField = new ScopeContext(
                "aph-1", "APH", (short) 40, "COE_LAB_AND_REPORTING_LINE",
                Set.of("VIEW_REPORTS"), "loc-chn", null,
                false, Set.of("aph-1"), Set.of(), Set.of());
        when(scopeService.currentScope()).thenReturn(aphWithoutLabField);
        when(repository.findCoeLabIdByHeadUserId("aph-1")).thenReturn(Optional.of("coe-srm"));
        when(repository.findCoeLabById("coe-srm")).thenReturn(Optional.of(
                new CoeLabHeader("coe-srm", "SRM-COE", "SRM CoE", "Chennai")));
        when(repository.findScopedEngineersInCoeLab("coe-srm")).thenReturn(List.of());
        when(repository.findLabTaskSummary("coe-srm", List.of(), LocalDate.of(2026, 11, 28)))
                .thenReturn(new TaskSummary(2L, 1L));

        CoeHeadDashboardResponse result = service.getDashboard(null, null);

        assertThat(result.coeLabId()).isEqualTo("coe-srm");
        assertThat(result.averageUtilisationPercent()).isZero();
        assertThat(result.dailyLogsTotalEngineers()).isZero();
        assertThat(result.openTasksCount()).isEqualTo(2L);
        assertThat(result.overdueTasksCount()).isEqualTo(1L);
        assertThat(result.workloadByEngineer()).isEmpty();
    }

    @Test
    void getDashboard_asstPracticeHeadCanQueryOwnLab() {
        when(scopeService.currentScope()).thenReturn(aphScope);
        when(repository.findCoeLabById("coe-srm")).thenReturn(Optional.of(
                new CoeLabHeader("coe-srm", "SRM-COE", "SRM CoE", "Chennai")));
        when(repository.findScopedEngineersInCoeLab("coe-srm")).thenReturn(List.of());
        when(repository.findLabTaskSummary("coe-srm", List.of(), LocalDate.of(2026, 11, 28)))
                .thenReturn(TaskSummary.EMPTY);

        CoeHeadDashboardResponse result = service.getDashboard(null, "coe-srm");
        assertThat(result.coeLabCode()).isEqualTo("SRM-COE");
    }

    @Test
    void getDashboard_ceoCanQuerySpecificCoeLabId() {
        when(scopeService.currentScope()).thenReturn(ceoScope);
        when(repository.findCoeLabById("coe-gla")).thenReturn(Optional.of(
                new CoeLabHeader("coe-gla", "GLA-COE", "GLA CoE", "Mathura")));
        when(repository.findScopedEngineersInCoeLab("coe-gla")).thenReturn(List.of());
        when(repository.findLabTaskSummary("coe-gla", List.of(), LocalDate.of(2026, 11, 28)))
                .thenReturn(TaskSummary.EMPTY);

        CoeHeadDashboardResponse result = service.getDashboard(LocalDate.of(2026, 11, 27), "coe-gla");

        assertThat(result.coeLabId()).isEqualTo("coe-gla");
        assertThat(result.date()).isEqualTo(LocalDate.of(2026, 11, 27));
        assertThat(result.dailyLogsDateLabel()).isEqualTo("Fri 27 Nov");
    }

    @Test
    void getDashboard_ceoOmittingCoeLabIdWithNoAssignedLab_throwsBusinessRule() {
        when(scopeService.currentScope()).thenReturn(ceoScope);
        when(repository.findCoeLabIdByHeadUserId("ceo-1")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getDashboard(null, null))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("coeLabId");
    }

    @Test
    void getDashboard_coeHeadRequestingOtherCoeLabId_throwsResourceNotFound404() {
        assertThatThrownBy(() -> service.getDashboard(null, "coe-gla"))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(repository, never()).findCoeLabById(any());
    }

    @Test
    void getDashboard_labHeadGetsTheLabTheyHeadNotTheLabOnTheirProfile() {
        when(repository.findCoeLabIdByHeadUserId("coe-head-1")).thenReturn(Optional.of("coe-gla"));
        when(repository.findCoeLabById("coe-gla")).thenReturn(Optional.of(
                new CoeLabHeader("coe-gla", "GLA-COE", "GLA CoE", "Mathura")));
        when(repository.findScopedEngineersInCoeLab("coe-gla")).thenReturn(List.of());
        when(repository.findLabTaskSummary("coe-gla", List.of(), LocalDate.of(2026, 11, 28)))
                .thenReturn(TaskSummary.EMPTY);

        assertThat(service.getDashboard(null, null).coeLabId()).isEqualTo("coe-gla");
        assertThat(service.getDashboard(null, "coe-gla").coeLabId()).isEqualTo("coe-gla");
        assertThatThrownBy(() -> service.getDashboard(null, "coe-srm"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void getDashboard_beforeTheCutoffShowsYesterdaysLogsButTodaysOverdueTasks() {
        // 2026-12-01T04:30:00Z = Tuesday 2026-12-01 10:00 IST
        service = new CoeHeadDashboardServiceImpl(
                repository, scopeService, Clock.fixed(Instant.parse("2026-12-01T04:30:00Z"), ZoneOffset.UTC));
        when(repository.findCoeLabById("coe-srm")).thenReturn(Optional.of(
                new CoeLabHeader("coe-srm", "SRM-COE", "SRM CoE", "Chennai")));
        when(repository.findScopedEngineersInCoeLab("coe-srm")).thenReturn(List.of(
                new ScopedEngineerRow("eng-1", "Asha", "SE", "Software Engineer", "Chennai", 40)));
        when(repository.findLabTaskSummary("coe-srm", List.of("eng-1"), LocalDate.of(2026, 12, 1)))
                .thenReturn(new TaskSummary(3L, 1L));
        when(repository.countDailyLogsClosed(List.of("eng-1"), LocalDate.of(2026, 11, 30))).thenReturn(1L);

        CoeHeadDashboardResponse result = service.getDashboard(null, null);

        assertThat(result.dailyLogsDateLabel()).isEqualTo("Mon 30 Nov");
        assertThat(result.dailyLogsClosedCount()).isEqualTo(1L);
        assertThat(result.overdueTasksCount()).isEqualTo(1L);
    }

    @Test
    void getDashboard_ceoRequestingMissingCoeLabId_throwsResourceNotFound404() {
        when(scopeService.currentScope()).thenReturn(ceoScope);
        when(repository.findCoeLabById("missing-lab")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getDashboard(null, "missing-lab"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void getDashboard_unauthorizedRolesOrMissingPermission_throwsAccessDenied() {
        ScopeContext seScope = new ScopeContext(
                "se-1", "SE", (short) 20, "OWN", Set.of("LOG_TIMESHEET"),
                "loc-chn", "coe-srm", false, Set.of("se-1"), Set.of(), Set.of());
        when(scopeService.currentScope()).thenReturn(seScope);
        assertThatThrownBy(() -> service.getDashboard(null, null))
                .isInstanceOf(AccessDeniedException.class);

        ScopeContext engLeadScope = new ScopeContext(
                "el-1", "ENG_LEAD", (short) 60, "REPORTING_LINE", Set.of("VIEW_REPORTS"),
                "loc-chn", "coe-srm", false, Set.of("el-1"), Set.of(), Set.of());
        when(scopeService.currentScope()).thenReturn(engLeadScope);
        assertThatThrownBy(() -> service.getDashboard(null, null))
                .isInstanceOf(AccessDeniedException.class);

        verifyNoInteractions(repository);
    }

    @Test
    void getDashboard_defaultDateOnSundayUsesSaturdayAndIstBetweenMidnightAnd0530() {
        // 2026-11-28T20:00:00Z = Sunday 2026-11-29 01:30 IST -> latest working day is Saturday 2026-11-28
        Clock sundayEarlyIstClock = Clock.fixed(Instant.parse("2026-11-28T20:00:00Z"), ZoneOffset.UTC);
        CoeHeadDashboardServiceImpl sundayService =
                new CoeHeadDashboardServiceImpl(repository, scopeService, sundayEarlyIstClock);

        when(repository.findCoeLabById("coe-srm")).thenReturn(Optional.of(
                new CoeLabHeader("coe-srm", "SRM-COE", "SRM CoE", "Chennai")));
        when(repository.findScopedEngineersInCoeLab("coe-srm")).thenReturn(List.of());
        when(repository.findLabTaskSummary("coe-srm", List.of(), LocalDate.of(2026, 11, 29)))
                .thenReturn(TaskSummary.EMPTY);

        CoeHeadDashboardResponse result = sundayService.getDashboard(null, null);

        assertThat(result.date()).isEqualTo(LocalDate.of(2026, 11, 28));
        assertThat(result.dailyLogsDateLabel()).isEqualTo("Sat 28 Nov");
        verify(repository).findLabTaskSummary("coe-srm", List.of(), LocalDate.of(2026, 11, 29));
    }

    @Test
    void getDashboard_explicitSundayDate_throwsBusinessRule() {
        assertThatThrownBy(() -> service.getDashboard(LocalDate.of(2026, 11, 29), null))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Sundays");
        verifyNoInteractions(repository);
    }

    @Test
    void getDashboard_zeroCapacityHoursAvoidsDivisionByZero() {
        LocalDate saturday = LocalDate.of(2026, 11, 28);
        when(repository.findCoeLabById("coe-srm")).thenReturn(Optional.of(
                new CoeLabHeader("coe-srm", "SRM-COE", "SRM CoE", "Chennai")));
        when(repository.findScopedEngineersInCoeLab("coe-srm")).thenReturn(List.of(
                new ScopedEngineerRow("eng-1", "Asha", "SE", "Software Engineer", "Chennai", 0)
        ));
        when(repository.findActiveProjectAllocationsByUserIds(List.of("eng-1")))
                .thenReturn(Map.of("eng-1", new ProjectAllocation(10, 1L)));
        when(repository.findOpenTaskCountsByUserIds(List.of("eng-1"))).thenReturn(Map.of());
        when(repository.findLabTaskSummary("coe-srm", List.of("eng-1"), saturday)).thenReturn(TaskSummary.EMPTY);
        when(repository.countDailyLogsClosed(List.of("eng-1"), saturday)).thenReturn(0L);

        CoeHeadDashboardResponse result = service.getDashboard(null, null);

        assertThat(result.workloadByEngineer().get(0).plannedHoursWeek().utilisationPercent()).isZero();
        assertThat(result.workloadByEngineer().get(0).flag()).isEqualTo("UNDER_50");
        assertThat(result.averageUtilisationPercent()).isZero();
    }
}
